package com.hrms.controller;

import com.hrms.dto.request.ClockInRequest;
import com.hrms.dto.request.ClockOutRequest;
import com.hrms.dto.response.ActiveWorkerDto;
import com.hrms.dto.response.AttendanceLogDto;
import com.hrms.dto.response.PagedResponse;
import com.hrms.service.AttendanceService;
import jakarta.validation.Valid;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/attendance")
public class AttendanceController {

    private final AttendanceService attendanceService;

    public AttendanceController(AttendanceService attendanceService) {
        this.attendanceService = attendanceService;
    }

    @PostMapping("/clock-in")
    public ResponseEntity<Map<String, String>> clockIn(@Valid @RequestBody ClockInRequest request) {
        attendanceService.clockIn(request.getWorkerId(), request.getSiteId());
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(Map.of("message", "Clock-in recorded successfully"));
    }

    @PostMapping("/clock-out")
    public ResponseEntity<AttendanceLogDto> clockOut(@Valid @RequestBody ClockOutRequest request) {
        AttendanceLogDto result = attendanceService.clockOut(request.getWorkerId());
        return ResponseEntity.ok(result);
    }

    // LF-203: Served exclusively from Redis — no DB query
    @GetMapping("/active")
    public ResponseEntity<List<ActiveWorkerDto>> getActiveWorkers() {
        return ResponseEntity.ok(attendanceService.getActiveWorkers());
    }

    // LF-203: Paginated response with metadata — no full table dump
    @GetMapping("/log")
    public ResponseEntity<PagedResponse<AttendanceLogDto>> getAttendanceLog(
            @RequestParam Long workerId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {

        Pageable pageable = PageRequest.of(page, Math.min(size, 100),
                Sort.by(Sort.Direction.DESC, "clockIn"));

        PagedResponse<AttendanceLogDto> response = attendanceService.getAttendanceLog(
                workerId,
                from.atStartOfDay(),
                to.atTime(LocalTime.MAX),
                pageable);

        return ResponseEntity.ok(response);
    }
}
