package com.gvp.marifariyaad.dto;

import com.gvp.marifariyaad.entity.Department;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class DepartmentResponse {

    private Long id;
    private String code;
    private String nameEn;
    private String nameGu;
    private String nameHi;
    private int displayOrder;
    private boolean active;
    private Long adminUserId;
    private String adminName;
    private String adminEmail;

    public static DepartmentResponse fromEntity(Department d) {
        return new DepartmentResponse(
                d.getId(),
                d.getCode(),
                d.getNameEn(),
                d.getNameGu(),
                d.getNameHi(),
                d.getDisplayOrder(),
                d.isActive(),
                d.getAdminUser() != null ? d.getAdminUser().getId() : null,
                d.getAdminUser() != null ? d.getAdminUser().getFullName() : null,
                d.getAdminUser() != null ? d.getAdminUser().getEmail() : null
        );
    }
}
