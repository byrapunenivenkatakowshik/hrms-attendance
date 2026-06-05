package com.hrms.dto.request;

import com.hrms.enums.Designation;
import jakarta.validation.constraints.*;
import lombok.Data;

import java.math.BigDecimal;

@Data
public class WorkerRequest {
    @NotBlank(message = "name is required")
    private String name;

    @NotBlank(message = "phone is required")
    @Pattern(regexp = "^[6-9]\\d{9}$", message = "phone must be a valid 10-digit Indian mobile number")
    private String phone;

    @NotNull(message = "designation is required")
    private Designation designation;

    @NotNull(message = "dailyWageRate is required")
    @DecimalMin(value = "0.01", message = "dailyWageRate must be positive")
    private BigDecimal dailyWageRate;
}
