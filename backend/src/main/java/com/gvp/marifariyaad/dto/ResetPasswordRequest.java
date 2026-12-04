package com.gvp.marifariyaad.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class ResetPasswordRequest {

    @NotBlank(message = "Email is required")
    @Pattern(
        regexp = "(?i)^[A-Za-z0-9._%+\\-]+@gujaratvidyapith\\.org$",
        message = "Please use your official Gujarat Vidyapith email address ending with @gujaratvidyapith.org."
    )
    private String email;

    @NotBlank(message = "OTP is required")
    private String otp;

    @NotBlank(message = "New password is required")
    @Size(min = 6, message = "Password must be at least 6 characters long")
    private String newPassword;
}
