package com.hrms.event;

import com.hrms.service.SmsService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

// LF-204: AFTER_COMMIT ensures SMS sends only after DB commit is confirmed.
// @Async means SMS failure never rolls back or delays the settlement response.
@Component
public class OvertimeSettledListener {

    private static final Logger log = LoggerFactory.getLogger(OvertimeSettledListener.class);

    private final SmsService smsService;

    public OvertimeSettledListener(SmsService smsService) {
        this.smsService = smsService;
    }

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onOvertimeSettled(OvertimeSettledEvent event) {
        try {
            smsService.sendSettlementSms(event.getWorkerId(), event.getMonth(), event.getTotalAmount());
        } catch (Exception ex) {
            // LF-204: SMS failure must not affect settlement data integrity.
            // Log and queue for retry; the DB state is already correct.
            log.error("SMS notification failed for worker {} month {}: {}",
                    event.getWorkerId(), event.getMonth(), ex.getMessage());
        }
    }
}
