package com.hrms.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.YearMonth;

@Service
public class SmsService {

    private static final Logger log = LoggerFactory.getLogger(SmsService.class);

    public void sendSettlementSms(Long workerId, YearMonth month, BigDecimal amount) {
        // Stub: replace with actual SMS gateway (Twilio, MSG91, etc.)
        log.info("[SMS] Worker {} — {} overtime settled: ₹{}", workerId, month, amount);
    }
}
