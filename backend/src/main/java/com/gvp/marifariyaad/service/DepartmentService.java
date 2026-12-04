package com.gvp.marifariyaad.service;

import com.gvp.marifariyaad.dto.DepartmentRequest;
import com.gvp.marifariyaad.dto.DepartmentResponse;
import com.gvp.marifariyaad.entity.Department;
import com.gvp.marifariyaad.entity.Role;
import com.gvp.marifariyaad.entity.User;
import com.gvp.marifariyaad.exception.BadRequestException;
import com.gvp.marifariyaad.exception.ResourceNotFoundException;
import com.gvp.marifariyaad.repository.DepartmentRepository;
import com.gvp.marifariyaad.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class DepartmentService {

    private final DepartmentRepository departmentRepository;
    private final UserRepository userRepository;

    @Transactional(readOnly = true)
    public List<DepartmentResponse> listDepartments(boolean activeOnly) {
        List<Department> depts = activeOnly
                ? departmentRepository.findAllByActiveTrueOrderByDisplayOrderAsc()
                : departmentRepository.findAllByOrderByDisplayOrderAsc();
        return depts.stream().map(DepartmentResponse::fromEntity).toList();
    }

    @Transactional
    public DepartmentResponse createDepartment(DepartmentRequest request) {
        String normalizedCode = normalizeCode(request.getCode());
        if ("OTHER".equalsIgnoreCase(normalizedCode)) {
            throw new BadRequestException("\"OTHER\" is reserved as the single special selection option.");
        }
        if (departmentRepository.existsByCodeIgnoreCase(normalizedCode)) {
            throw new BadRequestException("A department with code \"" + normalizedCode + "\" already exists.");
        }

        User adminUser = resolveValidAdminUser(request.getAdminUserId());

        int order = request.getDisplayOrder() != null && request.getDisplayOrder() > 0
                ? request.getDisplayOrder()
                : (int) departmentRepository.count() + 1;

        Department dept = Department.builder()
                .code(normalizedCode)
                .nameEn(request.getNameEn().trim())
                .nameGu(request.getNameGu().trim())
                .nameHi(request.getNameHi().trim())
                .displayOrder(order)
                .active(request.getActive() == null || request.getActive())
                .adminUser(adminUser)
                .build();

        return DepartmentResponse.fromEntity(departmentRepository.save(dept));
    }

    @Transactional
    public DepartmentResponse updateDepartment(String code, DepartmentRequest request) {
        Department dept = departmentRepository.findByCode(code.trim())
                .orElseThrow(() -> new ResourceNotFoundException("Department not found: " + code));

        User adminUser = resolveValidAdminUser(request.getAdminUserId());

        dept.setNameEn(request.getNameEn().trim());
        dept.setNameGu(request.getNameGu().trim());
        dept.setNameHi(request.getNameHi().trim());
        if (request.getDisplayOrder() != null && request.getDisplayOrder() > 0) {
            dept.setDisplayOrder(request.getDisplayOrder());
        }
        if (request.getActive() != null) {
            dept.setActive(request.getActive());
        }
        dept.setAdminUser(adminUser);

        return DepartmentResponse.fromEntity(departmentRepository.save(dept));
    }

    private User resolveValidAdminUser(Long adminUserId) {
        User user = userRepository.findById(adminUserId)
                .orElseThrow(() -> new BadRequestException("Assigned department administrator account was not found."));
        if (user.getRole() != Role.ADMIN) {
            throw new BadRequestException("Assigned department administrator must have ADMIN role.");
        }
        if (!user.isEnabled()) {
            throw new BadRequestException("Assigned department administrator account is disabled.");
        }
        return user;
    }

    private String normalizeCode(String rawCode) {
        String cleaned = rawCode == null ? "" : rawCode.trim().toUpperCase().replaceAll("[^A-Z0-9_]+", "_");
        cleaned = cleaned.replaceAll("^_+|_+$", "");
        if (cleaned.isEmpty() || cleaned.length() > 40) {
            throw new BadRequestException("Department code must be 1-40 alphanumeric/underscore characters.");
        }
        return cleaned;
    }
}

