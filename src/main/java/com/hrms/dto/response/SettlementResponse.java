package com.hrms.dto.response;

import lombok.AllArgsConstructor;
import lombok.Data;

import java.math.BigDecimal;

@Data
@AllArgsConstructor
public class SettlementResponse {
    private Long workerId;
    private String month;
    private int entriesSettled;
    private BigDecimal totalAmountSettled;
    private String message;
}
