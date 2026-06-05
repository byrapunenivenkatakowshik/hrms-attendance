package com.hrms.service;

import com.hrms.dto.response.OvertimeSummaryDto;
import com.hrms.dto.response.SettlementResponse;
import com.hrms.entity.OvertimeEntry;
import com.hrms.entity.Worker;
import com.hrms.enums.SettlementStatus;
import com.hrms.event.OvertimeSettledEvent;
import com.hrms.exception.BusinessException;
import com.hrms.exception.ErrorCode;
import com.hrms.repository.OvertimeEntryRepository;
import com.hrms.repository.WorkerRepository;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.List;

@Service
public class OvertimeService {

    private final WorkerRepository workerRepository;
    private final OvertimeEntryRepository overtimeEntryRepository;
    private final MinWageApiClient minWageApiClient;
    private final ApplicationEventPublisher eventPublisher;

    public OvertimeService(WorkerRepository workerRepository,
                           OvertimeEntryRepository overtimeEntryRepository,
                           MinWageApiClient minWageApiClient,
                           ApplicationEventPublisher eventPublisher) {
        this.workerRepository = workerRepository;
        this.overtimeEntryRepository = overtimeEntryRepository;
        this.minWageApiClient = minWageApiClient;
        this.eventPublisher = eventPublisher;
    }

    // LF-205: External API call happens BEFORE @Transactional opens a DB connection.
    // Holding a HikariCP connection idle during a 3-5s external call exhausts the pool
    // under concurrent requests. Fetch external data first, pass it into the DB method.
    public OvertimeSummaryDto getOvertimeSummary(Long workerId, YearMonth month) {
        BigDecimal minWageRate = minWageApiClient.fetchCurrentMinWageRate();
        return buildSummary(workerId, month, minWageRate);
    }

    @Transactional(readOnly = true)
    public OvertimeSummaryDto buildSummary(Long workerId, YearMonth month, BigDecimal minWageRate) {
        Worker worker = workerRepository.findById(workerId)
                .orElseThrow(() -> new BusinessException(ErrorCode.WORKER_NOT_FOUND,
                        "Worker not found: " + workerId));

        List<OvertimeEntry> entries = overtimeEntryRepository.findByWorkerAndDateRange(
                workerId, month.atDay(1), month.atEndOfMonth());

        double totalOtHours = entries.stream().mapToDouble(OvertimeEntry::getOvertimeHours).sum();
        BigDecimal totalPayout = entries.stream()
                .map(OvertimeEntry::getAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        boolean anyPending = entries.stream()
                .anyMatch(e -> e.getSettlementStatus() == SettlementStatus.PENDING);
        SettlementStatus overallStatus = anyPending ? SettlementStatus.PENDING : SettlementStatus.SETTLED;

        List<OvertimeSummaryDto.OvertimeDayBreakdown> breakdown = entries.stream()
                .map(e -> OvertimeSummaryDto.OvertimeDayBreakdown.builder()
                        .date(e.getDate().toString())
                        .overtimeHours(e.getOvertimeHours())
                        .amount(e.getAmount())
                        .status(e.getSettlementStatus())
                        .build())
                .toList();

        return OvertimeSummaryDto.builder()
                .workerId(workerId)
                .workerName(worker.getName())
                .month(month.toString())
                .totalOvertimeHours(totalOtHours)
                .totalPayoutAmount(totalPayout)
                .overallStatus(overallStatus)
                .breakdown(breakdown)
                .build();
    }

    // LF-204: Entire settlement is one atomic @Transactional operation.
    // All entries settle together or none do — no partial state.
    // The SMS event is published here but fires AFTER_COMMIT via OvertimeSettledListener.
    @Transactional
    public SettlementResponse settle(Long workerId, YearMonth month) {
        YearMonth currentMonth = YearMonth.now();
        if (!month.isBefore(currentMonth)) {
            throw new BusinessException(ErrorCode.CANNOT_SETTLE_CURRENT_MONTH,
                    "Cannot settle " + month + ". Only completed past months can be settled.");
        }

        workerRepository.findById(workerId)
                .orElseThrow(() -> new BusinessException(ErrorCode.WORKER_NOT_FOUND,
                        "Worker not found: " + workerId));

        List<OvertimeEntry> pendingEntries = overtimeEntryRepository.findByWorkerAndDateRangeAndStatus(
                workerId, month.atDay(1), month.atEndOfMonth(), SettlementStatus.PENDING);

        if (pendingEntries.isEmpty()) {
            throw new BusinessException(ErrorCode.NO_PENDING_ENTRIES,
                    "No PENDING overtime entries for worker " + workerId + " in " + month);
        }

        BigDecimal totalAmount = BigDecimal.ZERO;
        for (OvertimeEntry entry : pendingEntries) {
            entry.setSettlementStatus(SettlementStatus.SETTLED);
            totalAmount = totalAmount.add(entry.getAmount());
        }
        overtimeEntryRepository.saveAll(pendingEntries);

        // LF-204: Published inside transaction — listener fires only after commit succeeds.
        eventPublisher.publishEvent(
                new OvertimeSettledEvent(workerId, month, totalAmount, pendingEntries.size()));

        return new SettlementResponse(workerId, month.toString(), pendingEntries.size(),
                totalAmount, "Overtime for " + month + " settled successfully");
    }
}
