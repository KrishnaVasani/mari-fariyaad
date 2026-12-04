package com.gvp.marifariyaad.controller;

import com.gvp.marifariyaad.dto.PublicStatsResponse;
import com.gvp.marifariyaad.entity.ComplaintStatus;
import com.gvp.marifariyaad.repository.ComplaintRepository;
import com.gvp.marifariyaad.repository.DepartmentRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/public")
@RequiredArgsConstructor
public class PublicStatsController {

    private final ComplaintRepository complaintRepository;
    private final DepartmentRepository departmentRepository;

    @GetMapping("/stats")
    public ResponseEntity<PublicStatsResponse> getStats() {
        long total = complaintRepository.count();
        long resolved = complaintRepository.countByStatus(ComplaintStatus.Resolved);
        long activeDepts = departmentRepository.countByActiveTrue();
        return ResponseEntity.ok(new PublicStatsResponse(total, resolved, activeDepts, 6));
    }
}

