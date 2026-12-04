package com.gvp.marifariyaad.dto;

import jakarta.validation.constraints.*;
import lombok.Data;

@Data
public class RegisterRequest {

    @NotBlank(message = "Full name is required")
    private String fullName;

    @NotBlank(message = "Email is required")
    @Pattern(
        regexp = "(?i)^[A-Za-z0-9._%+\\-]+@gujaratvidyapith\\.org$",
        message = "Please use your official Gujarat Vidyapith email address ending with @gujaratvidyapith.org."
    )
    private String email;

    @NotBlank(message = "Mobile number is required")
    @Pattern(regexp = "^[0-9]{10}$", message = "Mobile number must be exactly 10 digits")
    private String mobile;

    @NotBlank(message = "Gender is required")
    private String gender;

    @NotBlank(message = "Password is required")
    @Size(min = 6, message = "Password must be at least 6 characters long")
    private String password;

    @NotBlank(message = "Please confirm your password")
    private String confirmPassword;

    @NotBlank(message = "Role is required")
    private String role;

    private String department;

    private String hostel;

    private String address;
}
