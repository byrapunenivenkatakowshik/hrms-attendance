package com.hrms.controller;

import com.hrms.dto.response.OvertimeSummaryDto;
import com.hrms.dto.response.SettlementResponse;
import com.hrms.service.OvertimeService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.YearMonth;

@RestController
@RequestMapping("/api/overtime")
public class OvertimeController {

    private final OvertimeService overtimeService;

    public OvertimeController(OvertimeService overtimeService) {
        this.overtimeService = overtimeService;
    }

    @GetMapping("/summary/{workerId}")
    public ResponseEntity<OvertimeSummaryDto> getOvertimeSummary(
            @PathVariable Long workerId,
            @RequestParam String month) {
        YearMonth ym = YearMonth.parse(month);
        return ResponseEntity.ok(overtimeService.getOvertimeSummary(workerId, ym));
    }

    @PostMapping("/settle/{workerId}")
    public ResponseEntity<SettlementResponse> settleOvertime(
            @PathVariable Long workerId,
            @RequestParam String month) {
        YearMonth ym = YearMonth.parse(month);
        return ResponseEntity.ok(overtimeService.settle(workerId, ym));
    }
}
