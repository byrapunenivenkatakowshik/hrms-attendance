package com.hrms.entity;

import com.hrms.enums.SettlementStatus;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDate;

@Entity
@Table(name = "overtime_entries", indexes = {
    @Index(name = "idx_overtime_worker_date", columnList = "worker_id, date"),
    @Index(name = "idx_overtime_status", columnList = "settlement_status"),
    @Index(name = "idx_overtime_worker_status", columnList = "worker_id, settlement_status")
})
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class OvertimeEntry {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "worker_id", nullable = false)
    private Worker worker;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "attendance_id", nullable = false)
    private AttendanceLog attendance;

    @Column(nullable = false)
    private LocalDate date;

    @Column(name = "overtime_hours", nullable = false)
    private Double overtimeHours;

    // Daily wage rate at time of work (reference for calculation audit)
    @Column(name = "overtime_rate_applied", nullable = false, precision = 10, scale = 2)
    private BigDecimal overtimeRateApplied;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal amount;

    @Enumerated(EnumType.STRING)
    @Column(name = "settlement_status", nullable = false, length = 10)
    private SettlementStatus settlementStatus = SettlementStatus.PENDING;
}
