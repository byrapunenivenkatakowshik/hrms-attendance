package com.hrms.dto.response;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.hrms.enums.Designation;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ActiveWorkerDto implements Serializable {
    private Long workerId;
    private String workerName;
    private Designation designation;
    private Long siteId;
    private String siteName;

    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
    private LocalDateTime clockInTime;

    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    public double getHoursOnSite() {
        if (clockInTime == null) return 0;
        return ChronoUnit.MINUTES.between(clockInTime, LocalDateTime.now()) / 60.0;
    }
}
