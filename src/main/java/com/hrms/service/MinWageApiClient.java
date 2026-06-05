package com.hrms.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.math.BigDecimal;

// LF-205: This client makes a synchronous external HTTP call (~3-5 seconds).
// It must be called BEFORE @Transactional methods open a DB connection.
// Holding a HikariCP connection while waiting on an external API exhausts the pool
// under concurrent load (20 req × 4s block > 10-connection pool = guaranteed timeout).
@Service
public class MinWageApiClient {

    private static final Logger log = LoggerFactory.getLogger(MinWageApiClient.class);
    private static final BigDecimal FALLBACK_MIN_WAGE = new BigDecimal("400.00");

    private final RestTemplate restTemplate;

    public MinWageApiClient(RestTemplate restTemplate) {
        this.restTemplate = restTemplate;
    }

    public BigDecimal fetchCurrentMinWageRate() {
        try {
            // Stub: real implementation would call government API
            // e.g. restTemplate.getForObject("https://labour.gov.in/api/minwage", BigDecimal.class)
            log.debug("Fetching minimum wage rate from external API");
            return FALLBACK_MIN_WAGE;
        } catch (Exception ex) {
            log.warn("Min wage API unavailable, using fallback rate: {}", ex.getMessage());
            return FALLBACK_MIN_WAGE;
        }
    }
}
