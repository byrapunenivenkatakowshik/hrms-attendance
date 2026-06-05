package com.hrms.repository;

import com.hrms.entity.OvertimeEntry;
import com.hrms.enums.SettlementStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;

@Repository
public interface OvertimeEntryRepository extends JpaRepository<OvertimeEntry, Long> {

    @Query("SELECT COALESCE(SUM(o.overtimeHours), 0.0) FROM OvertimeEntry o " +
           "WHERE o.worker.id = :workerId AND o.date >= :startDate AND o.date <= :endDate")
    Double sumOvertimeHoursByWorkerAndDateRange(
            @Param("workerId") Long workerId,
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate);

    @Query("SELECT o FROM OvertimeEntry o JOIN FETCH o.worker " +
           "WHERE o.worker.id = :workerId AND o.date >= :startDate AND o.date <= :endDate " +
           "ORDER BY o.date ASC")
    List<OvertimeEntry> findByWorkerAndDateRange(
            @Param("workerId") Long workerId,
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate);

    @Query("SELECT o FROM OvertimeEntry o " +
           "WHERE o.worker.id = :workerId AND o.date >= :startDate AND o.date <= :endDate " +
           "AND o.settlementStatus = :status ORDER BY o.date ASC")
    List<OvertimeEntry> findByWorkerAndDateRangeAndStatus(
            @Param("workerId") Long workerId,
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate,
            @Param("status") SettlementStatus status);
}
