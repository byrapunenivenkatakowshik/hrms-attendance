package com.hrms.event;

import lombok.Getter;

import java.math.BigDecimal;
import java.time.YearMonth;

// LF-204: Published inside @Transactional settlement method.
// The listener uses AFTER_COMMIT phase, so SMS only fires when DB commit succeeds.
// If the transaction rolls back, this event is discarded — no premature SMS.
@Getter
public class OvertimeSettledEvent {
    private final Long workerId;
    private final YearMonth month;
    private final BigDecimal totalAmount;
    private final int entriesCount;

    public OvertimeSettledEvent(Long workerId, YearMonth month, BigDecimal totalAmount, int entriesCount) {
        this.workerId = workerId;
        this.month = month;
        this.totalAmount = totalAmount;
        this.entriesCount = entriesCount;
    }
}
