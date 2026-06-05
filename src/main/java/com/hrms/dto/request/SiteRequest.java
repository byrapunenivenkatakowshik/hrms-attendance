package com.hrms.dto.request;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class SiteRequest {
    @NotBlank(message = "name is required")
    private String name;

    @NotBlank(message = "location is required")
    private String location;
}
