package com.gvp.marifariyaad.dto;

import com.gvp.marifariyaad.entity.User;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class AdminUserResponse {
    private Long id;
    private String fullName;
    private String email;
    private String mobile;
    private String gender;
    private String role;
    private String campusRole;
    private String department;
    private String hostel;
    private boolean enabled;
    private LocalDateTime createdAt;
    private long complaintCount;

    public static AdminUserResponse fromEntity(User u, long complaintCount) {
        return new AdminUserResponse(
                u.getId(),
                u.getFullName(),
                u.getEmail(),
                u.getMobile(),
                u.getGender(),
                u.getRole().name(),
                u.getCampusRole(),
                u.getDepartment(),
                u.getHostel(),
                u.isEnabled(),
                u.getCreatedAt(),
                complaintCount
        );
    }
}

