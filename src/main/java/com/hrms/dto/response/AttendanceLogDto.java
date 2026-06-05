package com.hrms.dto.response;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.hrms.entity.AttendanceLog;
import com.hrms.enums.Designation;
import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@Builder
public class AttendanceLogDto {
    private Long id;
    private Long workerId;
    private String workerName;
    private Designation designation;
    private Long siteId;
    private String siteName;

    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
    private LocalDateTime clockIn;

    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
    private LocalDateTime clockOut;

    private Double totalHours;
    private Double overtimeHours;
    private boolean flagged;

    public static AttendanceLogDto from(AttendanceLog log) {
        return AttendanceLogDto.builder()
                .id(log.getId())
                .workerId(log.getWorker().getId())
                .workerName(log.getWorker().getName())
                .designation(log.getWorker().getDesignation())
                .siteId(log.getSite().getId())
                .siteName(log.getSite().getName())
                .clockIn(log.getClockIn())
                .clockOut(log.getClockOut())
                .totalHours(log.getTotalHours())
                .overtimeHours(log.getOvertimeHours())
                .flagged(log.isFlagged())
                .build();
    }
}
