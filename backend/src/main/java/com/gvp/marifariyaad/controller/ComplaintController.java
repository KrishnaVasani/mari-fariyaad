package com.gvp.marifariyaad.controller;

import com.gvp.marifariyaad.dto.*;
import com.gvp.marifariyaad.entity.Complaint;
import com.gvp.marifariyaad.entity.ComplaintStatus;
import com.gvp.marifariyaad.security.UserPrincipal;
import com.gvp.marifariyaad.service.ComplaintService;
import com.gvp.marifariyaad.service.ExcelExportService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;

@RestController
@RequestMapping("/api/complaints")
@RequiredArgsConstructor
public class ComplaintController {

    private final ComplaintService complaintService;
    private final ExcelExportService excelExportService;

    @PostMapping(consumes = {"multipart/form-data"})
    public ResponseEntity<ComplaintResponse> submit(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam String title,
            @RequestParam String category,
            @RequestParam(required = false) String categoryName,
            @RequestParam String locationType,
            @RequestParam String building,
            @RequestParam(required = false) String floor,
            @RequestParam(required = false) String room,
            @RequestParam(required = false) String departmentCode,
            @RequestParam(required = false) String otherDepartmentDescription,
            @RequestParam(required = false) String hostel,
            @RequestParam String description,
            @RequestParam(required = false) String priority,
            @RequestParam(required = false, defaultValue = "false") Boolean isEmergency,
            @RequestParam(required = false) MultipartFile photo,
            @RequestParam(required = false) MultipartFile video) {

        ComplaintResponse complaint = complaintService.submitComplaint(
                principal.getUser(), title, category, categoryName, locationType, building, floor, room,
                departmentCode, otherDepartmentDescription, hostel, description, priority, isEmergency, photo, video);

        return ResponseEntity.ok(complaint);
    }

    @GetMapping
    public ResponseEntity<List<ComplaintResponse>> myComplaints(@AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(complaintService.getComplaintsForUser(principal.getUser()));
    }

    @GetMapping("/stats")
    public ResponseEntity<DashboardStatsResponse> myStats(@AuthenticationPrincipal UserPrincipal principal) {
        List<Complaint> list = complaintService.getComplaintEntitiesForUser(principal.getUser());
        long total = list.size();
        long pending = list.stream().filter(c -> c.getStatus() == ComplaintStatus.Pending).count();
        long inProgress = list.stream().filter(c -> c.getStatus() == ComplaintStatus.In_Progress || c.getStatus() == ComplaintStatus.Assigned).count();
        long resolved = list.stream().filter(c -> c.getStatus() == ComplaintStatus.Resolved).count();
        return ResponseEntity.ok(new DashboardStatsResponse(total, pending, inProgress, resolved));
    }

    @GetMapping("/search")
    public ResponseEntity<List<ComplaintResponse>> search(@AuthenticationPrincipal UserPrincipal principal,
                                                            @RequestParam String query) {
        return ResponseEntity.ok(complaintService.search(query, principal.getUser()));
    }

    @GetMapping("/{ticketId}")
    public ResponseEntity<ComplaintResponse> getByTicketId(@AuthenticationPrincipal UserPrincipal principal,
                                                             @PathVariable String ticketId) {
        return ResponseEntity.ok(complaintService.getByTicketId(ticketId, principal.getUser()));
    }

    @GetMapping("/admin/all")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<List<ComplaintResponse>> allComplaints() {
        return ResponseEntity.ok(complaintService.getAllComplaints());
    }

    @GetMapping("/admin/export/excel")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<byte[]> exportExcel(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String departmentCode,
            @RequestParam(required = false) String priority,
            @RequestParam(required = false) String query) throws IOException {

        List<ComplaintResponse> complaints = complaintService.getAllComplaints().stream()
                .filter(c -> status == null || status.isBlank() || status.equalsIgnoreCase("ALL")
                        || status.equalsIgnoreCase(c.getStatus()))
                .filter(c -> departmentCode == null || departmentCode.isBlank() || departmentCode.equalsIgnoreCase("ALL")
                        || departmentCode.equalsIgnoreCase(c.getDepartmentCode()))
                .filter(c -> priority == null || priority.isBlank() || priority.equalsIgnoreCase("ALL")
                        || priority.equalsIgnoreCase(c.getPriority()))
                .filter(c -> {
                    if (query == null || query.isBlank()) return true;
                    String q = query.trim().toLowerCase();
                    return (c.getTicketId() != null && c.getTicketId().toLowerCase().contains(q))
                            || (c.getEmail() != null && c.getEmail().toLowerCase().contains(q))
                            || (c.getTitle() != null && c.getTitle().toLowerCase().contains(q))
                            || (c.getCategoryName() != null && c.getCategoryName().toLowerCase().contains(q));
                })
                .toList();

        byte[] bytes = excelExportService.exportComplaintsReport(complaints);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=mari-fariyaad-complaints-report.xlsx")
                .contentType(MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .body(bytes);
    }

    @PutMapping("/{ticketId}/status")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ComplaintResponse> updateStatus(@PathVariable String ticketId,
                                                            @Valid @RequestBody ComplaintStatusUpdateRequest request) {
        return ResponseEntity.ok(complaintService.updateStatus(ticketId, request));
    }
}
