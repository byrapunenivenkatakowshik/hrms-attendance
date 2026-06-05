package com.hrms.repository;

import com.hrms.entity.AttendanceLog;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Optional;

@Repository
public interface AttendanceLogRepository extends JpaRepository<AttendanceLog, Long> {

    // LF-203: JOIN FETCH eliminates N+1 — Worker and Site loaded in one query
    @Query("SELECT a FROM AttendanceLog a JOIN FETCH a.worker JOIN FETCH a.site " +
           "WHERE a.worker.id = :workerId " +
           "AND a.clockIn >= :from AND a.clockIn <= :to")
    Page<AttendanceLog> findByWorkerAndDateRange(
            @Param("workerId") Long workerId,
            @Param("from") LocalDateTime from,
            @Param("to") LocalDateTime to,
            Pageable pageable);

    // Open attendance: clock_out IS NULL means worker is currently clocked in
    Optional<AttendanceLog> findByWorkerIdAndClockOutIsNull(Long workerId);

    boolean existsByWorkerIdAndClockOutIsNull(Long workerId);
}
