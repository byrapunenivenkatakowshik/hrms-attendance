package com.hrms.service;

import com.hrms.dto.response.ActiveWorkerDto;
import com.hrms.dto.response.AttendanceLogDto;
import com.hrms.dto.response.PagedResponse;
import com.hrms.entity.AttendanceLog;
import com.hrms.entity.OvertimeEntry;
import com.hrms.entity.Site;
import com.hrms.entity.Worker;
import com.hrms.enums.SettlementStatus;
import com.hrms.exception.BusinessException;
import com.hrms.exception.ErrorCode;
import com.hrms.repository.AttendanceLogRepository;
import com.hrms.repository.OvertimeEntryRepository;
import com.hrms.repository.SiteRepository;
import com.hrms.repository.WorkerRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;
import java.util.List;

@Service
public class AttendanceService {

    private static final double STANDARD_SHIFT_HOURS = 8.0;
    private static final double FLAG_THRESHOLD_HOURS = 16.0;
    private static final double MONTHLY_OT_CAP_HOURS = 60.0;
    private static final double OT_TIER1_LIMIT = 2.0;
    private static final double OT_RATE_TIER1 = 1.5;
    private static final double OT_RATE_TIER2 = 2.0;

    private final WorkerRepository workerRepository;
    private final SiteRepository siteRepository;
    private final AttendanceLogRepository attendanceLogRepository;
    private final OvertimeEntryRepository overtimeEntryRepository;
    private final RedisAttendanceService redisAttendanceService;

    public AttendanceService(WorkerRepository workerRepository,
                             SiteRepository siteRepository,
                             AttendanceLogRepository attendanceLogRepository,
                             OvertimeEntryRepository overtimeEntryRepository,
                             RedisAttendanceService redisAttendanceService) {
        this.workerRepository = workerRepository;
        this.siteRepository = siteRepository;
        this.attendanceLogRepository = attendanceLogRepository;
        this.overtimeEntryRepository = overtimeEntryRepository;
        this.redisAttendanceService = redisAttendanceService;
    }

    @Transactional
    public void clockIn(Long workerId, Long siteId) {
        Worker worker = workerRepository.findById(workerId)
                .orElseThrow(() -> new BusinessException(ErrorCode.WORKER_NOT_FOUND,
                        "Worker not found: " + workerId));

        if (!worker.isActive()) {
            throw new BusinessException(ErrorCode.WORKER_INACTIVE,
                    "Worker " + worker.getName() + " is not active");
        }

        Site site = siteRepository.findById(siteId)
                .orElseThrow(() -> new BusinessException(ErrorCode.SITE_NOT_FOUND,
                        "Site not found: " + siteId));

        if (!site.isActive()) {
            throw new BusinessException(ErrorCode.SITE_INACTIVE,
                    "Site " + site.getName() + " is not active");
        }

        if (attendanceLogRepository.existsByWorkerIdAndClockOutIsNull(workerId)) {
            AttendanceLog existing = attendanceLogRepository
                    .findByWorkerIdAndClockOutIsNull(workerId).get();
            throw new BusinessException(ErrorCode.DUPLICATE_CLOCK_IN,
                    "Worker is already clocked in at Site: " + existing.getSite().getName());
        }

        LocalDateTime now = LocalDateTime.now();

        AttendanceLog log = AttendanceLog.builder()
                .worker(worker)
                .site(site)
                .clockIn(now)
                .flagged(false)
                .build();
        attendanceLogRepository.save(log);

        ActiveWorkerDto dto = ActiveWorkerDto.builder()
                .workerId(worker.getId())
                .workerName(worker.getName())
                .designation(worker.getDesignation())
                .siteId(site.getId())
                .siteName(site.getName())
                .clockInTime(now)
                .build();
        redisAttendanceService.addActiveWorker(dto);
    }

    @Transactional
    public AttendanceLogDto clockOut(Long workerId) {
        workerRepository.findById(workerId)
                .orElseThrow(() -> new BusinessException(ErrorCode.WORKER_NOT_FOUND,
                        "Worker not found: " + workerId));

        AttendanceLog log = attendanceLogRepository.findByWorkerIdAndClockOutIsNull(workerId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_CLOCKED_IN,
                        "Worker " + workerId + " is not currently clocked in"));

        LocalDateTime now = LocalDateTime.now();
        log.setClockOut(now);

        double totalHours = ChronoUnit.MINUTES.between(log.getClockIn(), now) / 60.0;
        log.setTotalHours(totalHours);

        if (totalHours > FLAG_THRESHOLD_HOURS) {
            log.setFlagged(true);
        }

        double rawOtHours = Math.max(0, totalHours - STANDARD_SHIFT_HOURS);
        log.setOvertimeHours(rawOtHours);

        attendanceLogRepository.save(log);

        if (rawOtHours > 0) {
            createOvertimeEntry(log.getWorker(), log, rawOtHours);
        }

        redisAttendanceService.removeActiveWorker(workerId);

        return AttendanceLogDto.from(log);
    }

    // LF-203: Served from Redis only — DB not touched for the active list endpoint
    public List<ActiveWorkerDto> getActiveWorkers() {
        return redisAttendanceService.getAllActiveWorkers();
    }

    // LF-203: Paginated with JOIN FETCH — no N+1, no full table dump
    @Transactional(readOnly = true)
    public PagedResponse<AttendanceLogDto> getAttendanceLog(Long workerId,
                                                             LocalDateTime from,
                                                             LocalDateTime to,
                                                             Pageable pageable) {
        workerRepository.findById(workerId)
                .orElseThrow(() -> new BusinessException(ErrorCode.WORKER_NOT_FOUND,
                        "Worker not found: " + workerId));

        Page<AttendanceLog> page = attendanceLogRepository
                .findByWorkerAndDateRange(workerId, from, to, pageable);

        Page<AttendanceLogDto> dtoPage = page.map(AttendanceLogDto::from);
        return PagedResponse.from(dtoPage);
    }

    private void createOvertimeEntry(Worker worker, AttendanceLog log, double rawOtHours) {
        LocalDate date = log.getClockIn().toLocalDate();
        YearMonth month = YearMonth.from(date);

        double monthlyOtUsed = overtimeEntryRepository.sumOvertimeHoursByWorkerAndDateRange(
                worker.getId(), month.atDay(1), month.atEndOfMonth());

        double remainingCap = MONTHLY_OT_CAP_HOURS - monthlyOtUsed;
        if (remainingCap <= 0) return;

        double cappedOtHours = Math.min(rawOtHours, remainingCap);

        BigDecimal hourlyRate = worker.getDailyWageRate()
                .divide(BigDecimal.valueOf(8), 4, RoundingMode.HALF_UP);

        BigDecimal amount;
        if (cappedOtHours <= OT_TIER1_LIMIT) {
            amount = hourlyRate
                    .multiply(BigDecimal.valueOf(OT_RATE_TIER1))
                    .multiply(BigDecimal.valueOf(cappedOtHours));
        } else {
            BigDecimal tier1Pay = hourlyRate
                    .multiply(BigDecimal.valueOf(OT_RATE_TIER1))
                    .multiply(BigDecimal.valueOf(OT_TIER1_LIMIT));
            BigDecimal tier2Pay = hourlyRate
                    .multiply(BigDecimal.valueOf(OT_RATE_TIER2))
                    .multiply(BigDecimal.valueOf(cappedOtHours - OT_TIER1_LIMIT));
            amount = tier1Pay.add(tier2Pay);
        }

        OvertimeEntry entry = OvertimeEntry.builder()
                .worker(worker)
                .attendance(log)
                .date(date)
                .overtimeHours(cappedOtHours)
                .overtimeRateApplied(worker.getDailyWageRate())
                .amount(amount.setScale(2, RoundingMode.HALF_UP))
                .settlementStatus(SettlementStatus.PENDING)
                .build();

        overtimeEntryRepository.save(entry);
    }
}
