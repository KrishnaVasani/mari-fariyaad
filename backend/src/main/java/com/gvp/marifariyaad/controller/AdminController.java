package com.gvp.marifariyaad.controller;

import com.gvp.marifariyaad.dto.AdminUserResponse;
import com.gvp.marifariyaad.dto.ApiMessageResponse;
import com.gvp.marifariyaad.dto.UserResponse;
import com.gvp.marifariyaad.entity.ContactInquiry;
import com.gvp.marifariyaad.entity.Role;
import com.gvp.marifariyaad.entity.User;
import com.gvp.marifariyaad.exception.BadRequestException;
import com.gvp.marifariyaad.exception.ResourceNotFoundException;
import com.gvp.marifariyaad.repository.ComplaintRepository;
import com.gvp.marifariyaad.repository.ContactInquiryRepository;
import com.gvp.marifariyaad.repository.DepartmentRepository;
import com.gvp.marifariyaad.repository.UserRepository;
import com.gvp.marifariyaad.security.UserPrincipal;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/admin")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class AdminController {

    private final UserRepository userRepository;
    private final ComplaintRepository complaintRepository;
    private final DepartmentRepository departmentRepository;
    private final ContactInquiryRepository contactInquiryRepository;

    @GetMapping("/users")
    public ResponseEntity<List<AdminUserResponse>> listUsers() {
        List<AdminUserResponse> list = userRepository.findAllByOrderByCreatedAtDesc().stream()
                .map(u -> AdminUserResponse.fromEntity(u, complaintRepository.countByUserId(u.getId())))
                .toList();
        return ResponseEntity.ok(list);
    }

    @GetMapping("/admins")
    public ResponseEntity<List<UserResponse>> listAdmins() {
        List<UserResponse> admins = userRepository.findAllByRoleOrderByFullNameAsc(Role.ADMIN).stream()
                .filter(User::isEnabled)
                .map(UserResponse::fromEntity)
                .toList();
        return ResponseEntity.ok(admins);
    }

    @PutMapping("/users/{id}/enabled")
    public ResponseEntity<ApiMessageResponse> setUserEnabled(@AuthenticationPrincipal UserPrincipal principal,
                                                             @PathVariable Long id,
                                                             @RequestBody Map<String, Boolean> body) {
        if (principal != null && principal.getId().equals(id)) {
            throw new BadRequestException("You cannot disable your own administrator account.");
        }
        User user = userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("User not found."));
        boolean enabled = Boolean.TRUE.equals(body.get("enabled"));
        if (!enabled && departmentRepository.countByAdminUserId(user.getId()) > 0) {
            throw new BadRequestException("Reassign departments owned by this administrator before disabling the account.");
        }
        user.setEnabled(enabled);
        userRepository.save(user);
        return ResponseEntity.ok(ApiMessageResponse.of(true,
                enabled ? "User account enabled." : "User account disabled."));
    }

    @PutMapping("/users/{id}/role")
    public ResponseEntity<ApiMessageResponse> updateUserRole(@AuthenticationPrincipal UserPrincipal principal,
                                                             @PathVariable Long id,
                                                             @RequestBody Map<String, String> body) {
        if (principal != null && principal.getId().equals(id)) {
            throw new BadRequestException("You cannot change your own role.");
        }
        User user = userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("User not found."));
        Role newRole;
        try {
            newRole = Role.valueOf(String.valueOf(body.get("role")).trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new BadRequestException("Role must be USER or ADMIN.");
        }
        if (newRole == Role.USER && departmentRepository.countByAdminUserId(user.getId()) > 0) {
            throw new BadRequestException("Reassign departments owned by this administrator before changing role to USER.");
        }
        user.setRole(newRole);
        userRepository.save(user);
        return ResponseEntity.ok(ApiMessageResponse.of(true, "User role updated to " + newRole.name() + "."));
    }

    @GetMapping("/contacts")
    public ResponseEntity<List<ContactInquiry>> listContactInquiries() {
        return ResponseEntity.ok(contactInquiryRepository.findAllByOrderByCreatedAtDesc());
    }
}

