package com.hrms.dto.response;

import com.hrms.enums.SettlementStatus;
import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

@Data
@Builder
public class OvertimeSummaryDto {
    private Long workerId;
    private String workerName;
    private String month;
    private Double totalOvertimeHours;
    private BigDecimal totalPayoutAmount;
    private SettlementStatus overallStatus;
    private List<OvertimeDayBreakdown> breakdown;

    @Data
    @Builder
    public static class OvertimeDayBreakdown {
        private String date;
        private Double overtimeHours;
        private BigDecimal amount;
        private SettlementStatus status;
    }
}
