package com.gvp.marifariyaad.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class DepartmentRequest {

    @NotBlank(message = "Department code is required")
    private String code;

    @NotBlank(message = "English department name is required")
    private String nameEn;

    @NotBlank(message = "Gujarati department name is required")
    private String nameGu;

    @NotBlank(message = "Hindi department name is required")
    private String nameHi;

    private Integer displayOrder;

    private Boolean active = true;

    @NotNull(message = "Exactly one department administrator must be assigned")
    private Long adminUserId;
}

