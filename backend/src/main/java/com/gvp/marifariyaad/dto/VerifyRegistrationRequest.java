package com.gvp.marifariyaad.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.Data;

@Data
public class VerifyRegistrationRequest {

    @NotBlank(message = "Email is required")
    @Pattern(
        regexp = "(?i)^[A-Za-z0-9._%+\\-]+@gujaratvidyapith\\.org$",
        message = "Please use your official Gujarat Vidyapith email address ending with @gujaratvidyapith.org."
    )
    private String email;

    @NotBlank(message = "OTP is required")
    private String otp;
}
