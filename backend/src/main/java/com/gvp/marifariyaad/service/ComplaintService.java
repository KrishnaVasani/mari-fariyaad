package com.gvp.marifariyaad.service;

import com.gvp.marifariyaad.dto.ComplaintResponse;
import com.gvp.marifariyaad.dto.ComplaintStatusUpdateRequest;
import com.gvp.marifariyaad.entity.Complaint;
import com.gvp.marifariyaad.entity.ComplaintStatus;
import com.gvp.marifariyaad.entity.ComplaintTimeline;
import com.gvp.marifariyaad.entity.Department;
import com.gvp.marifariyaad.entity.User;
import com.gvp.marifariyaad.exception.BadRequestException;
import com.gvp.marifariyaad.exception.ResourceNotFoundException;
import com.gvp.marifariyaad.exception.UnauthorizedException;
import com.gvp.marifariyaad.repository.ComplaintRepository;
import com.gvp.marifariyaad.repository.DepartmentRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.security.SecureRandom;
import java.time.Year;
import java.util.List;

@Service
@RequiredArgsConstructor
public class ComplaintService {

    private final ComplaintRepository complaintRepository;
    private final DepartmentRepository departmentRepository;
    private final FileStorageService fileStorageService;
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();
    private static final String OTHER_DEPARTMENT_CODE = "OTHER";

    @Transactional
    public ComplaintResponse submitComplaint(User user,
                                             String title, String category, String categoryName,
                                             String locationType, String building, String floor, String room,
                                             String departmentCode, String otherDepartmentDescription,
                                             String hostel, String description, String priority, Boolean isEmergency,
                                             MultipartFile photo, MultipartFile video) {


        requireNotBlank(title, "Complaint title");
        requireNotBlank(category, "Complaint category");
        requireNotBlank(locationType, "Location sector");
        requireNotBlank(building, "Building name / block");
        requireNotBlank(description, "Complaint description");
        // Enforce minimum 50 words in description
        if (wordCount(description) < 50) {
            throw new BadRequestException("Complaint description must contain at least 50 words. Please provide sufficient details about your issue.");
        }
        boolean emergency = Boolean.TRUE.equals(isEmergency);
        String resolvedPriority = emergency ? "Emergency" : "Normal";

        boolean isUniversitySector = "University".equalsIgnoreCase(locationType.trim())
                || "Academic Department".equalsIgnoreCase(locationType.trim());
        if (isUniversitySector) {
            requireNotBlank(departmentCode, "Department");
        }

        DepartmentResolution deptRes = resolveDepartment(departmentCode, otherDepartmentDescription);

        String photoFileName = fileStorageService.storePhoto(photo);
        String videoFileName = fileStorageService.storeVideo(video);

        Complaint complaint = Complaint.builder()
                .ticketId(generateUniqueTicketId())
                .user(user)
                .title(title.trim())
                .category(category.trim())
                .categoryName(categoryName != null ? categoryName.trim() : null)
                .locationType(locationType.trim())
                .building(building.trim())
                .floor(trimOrNull(floor))
                .room(trimOrNull(room))
                .department(deptRes.departmentName())
                .departmentCode(deptRes.departmentCode())
                .otherDepartmentDescription(deptRes.otherDescription())
                .hostel(trimOrNull(hostel))
                .description(description.trim())
                .priority(resolvedPriority)
                .isEmergency(emergency)
                .status(ComplaintStatus.Pending)
                .assignedTo(null)
                .photoPath(photoFileName)
                .photoOriginalName(photo != null && !photo.isEmpty() ? photo.getOriginalFilename() : null)
                .videoPath(videoFileName)
                .videoOriginalName(video != null && !video.isEmpty() ? video.getOriginalFilename() : null)
                .build();

        Complaint saved = complaintRepository.save(complaint);

        ComplaintTimeline entry = ComplaintTimeline.builder()
                .complaint(saved)
                .status(ComplaintStatus.Pending)
                .note("Complaint submitted successfully by " + user.getFullName() + ".")
                .build();
        saved.getTimeline().add(entry);

        return ComplaintResponse.fromEntity(complaintRepository.save(saved));
    }

    @Transactional(readOnly = true)
    public List<ComplaintResponse> getComplaintsForUser(User user) {
        return toResponseList(complaintRepository.findAllByUserOrderBySubmittedAtDesc(user));
    }

    @Transactional(readOnly = true)
    public List<ComplaintResponse> getAllComplaints() {
        return toResponseList(complaintRepository.findAllByOrderBySubmittedAtDesc());
    }

    @Transactional(readOnly = true)
    public List<Complaint> getComplaintEntitiesForUser(User user) {
        return complaintRepository.findAllByUserOrderBySubmittedAtDesc(user);
    }

    @Transactional(readOnly = true)
    public ComplaintResponse getByTicketId(String ticketId, User requestingUser) {
        Complaint complaint = complaintRepository.findByTicketIdIgnoreCase(ticketId)
                .orElseThrow(() -> new ResourceNotFoundException("No complaint found with ticket ID: " + ticketId));
        enforceOwnershipOrAdmin(complaint, requestingUser);
        return ComplaintResponse.fromEntity(complaint);
    }

    @Transactional(readOnly = true)
    public List<ComplaintResponse> search(String query, User requestingUser) {
        boolean isAdmin = requestingUser.getRole().name().equals("ADMIN");
        List<Complaint> base = isAdmin ? complaintRepository.findAllByOrderBySubmittedAtDesc()
                : complaintRepository.findAllByUserOrderBySubmittedAtDesc(requestingUser);

        String normalized = query == null ? "" : query.trim().toLowerCase();
        if (normalized.isEmpty()) return toResponseList(base);

        List<Complaint> matches = base.stream()
                .filter(c -> c.getTicketId().toLowerCase().contains(normalized)
                        || (c.getUser() != null && c.getUser().getEmail().toLowerCase().contains(normalized))
                        || (c.getTitle() != null && c.getTitle().toLowerCase().contains(normalized)))
                .toList();
        return toResponseList(matches);
    }

    @Transactional
    public ComplaintResponse updateStatus(String ticketId, ComplaintStatusUpdateRequest request) {
        Complaint complaint = complaintRepository.findByTicketIdIgnoreCase(ticketId)
                .orElseThrow(() -> new ResourceNotFoundException("No complaint found with ticket ID: " + ticketId));

        ComplaintStatus newStatus;
        try {
            newStatus = ComplaintStatus.valueOf(request.getStatus().trim().replace(" ", "_"));
        } catch (IllegalArgumentException e) {
            throw new BadRequestException("Invalid status value: " + request.getStatus());
        }

        complaint.setStatus(newStatus);
        if (request.getAssignedTo() != null) {
            String trimmedAssignee = request.getAssignedTo().trim();
            complaint.setAssignedTo(trimmedAssignee.isEmpty() ? null : trimmedAssignee);
        }

        if (request.getDepartmentCode() != null && !request.getDepartmentCode().isBlank()) {
            DepartmentResolution deptRes = resolveDepartment(
                    request.getDepartmentCode(), request.getOtherDepartmentDescription());
            complaint.setDepartment(deptRes.departmentName());
            complaint.setDepartmentCode(deptRes.departmentCode());
            complaint.setOtherDepartmentDescription(deptRes.otherDescription());
        }

        Complaint saved = complaintRepository.save(complaint);

        String note = request.getNote() != null && !request.getNote().isBlank()
                ? request.getNote().trim()
                : "Status updated to " + newStatus.name().replace("_", " ") + "."
                + (complaint.getAssignedTo() != null ? " Assigned to: " + complaint.getAssignedTo() + "." : "")
                + (complaint.getDepartment() != null ? " Department: " + complaint.getDepartment() + "." : "");

        ComplaintTimeline entry = ComplaintTimeline.builder()
                .complaint(saved)
                .status(newStatus)
                .note(note)
                .build();
        saved.getTimeline().add(entry);

        return ComplaintResponse.fromEntity(complaintRepository.save(saved));
    }

    public void enforceOwnershipOrAdmin(Complaint complaint, User requestingUser) {
        boolean isAdmin = requestingUser.getRole().name().equals("ADMIN");
        boolean isOwner = complaint.getUser() != null && complaint.getUser().getId().equals(requestingUser.getId());
        if (!isAdmin && !isOwner) {
            throw new UnauthorizedException("You are not authorized to view this complaint.");
        }
    }

    private List<ComplaintResponse> toResponseList(List<Complaint> complaints) {
        return complaints.stream().map(ComplaintResponse::fromEntity).toList();
    }

    private record DepartmentResolution(String departmentCode, String departmentName, String otherDescription) {}

    private DepartmentResolution resolveDepartment(String departmentCode, String otherDepartmentDescription) {
        String normalizedCode = (departmentCode == null || departmentCode.isBlank())
                ? null : departmentCode.trim();
        if (normalizedCode == null) {
            return new DepartmentResolution(null, null, null);
        }
        if (OTHER_DEPARTMENT_CODE.equalsIgnoreCase(normalizedCode)) {
            requireNotBlank(otherDepartmentDescription,
                    "A description is required when selecting \"Other\" for Department");
            return new DepartmentResolution(OTHER_DEPARTMENT_CODE, "Other", otherDepartmentDescription.trim());
        }
        Department dept = departmentRepository.findByCode(normalizedCode)
                .filter(Department::isActive)
                .orElseThrow(() -> new BadRequestException(
                        "\"" + normalizedCode + "\" is not a recognized active department."));
        return new DepartmentResolution(dept.getCode(), dept.getNameEn(), null);
    }

    private void requireNotBlank(String value, String fieldLabel) {
        if (value == null || value.isBlank()) {
            throw new BadRequestException(fieldLabel + " is required.");
        }
    }
    private int wordCount(String text) {
    if (text == null || text.isBlank()) {
        return 0;
    }

    return text.trim().split("\\s+").length;
}

    private String trimOrNull(String val) {
        return (val == null || val.isBlank()) ? null : val.trim();
    }

    private String generateUniqueTicketId() {
        String ticketId;
        int attempts = 0;
        do {
            int randomNum = 100000 + SECURE_RANDOM.nextInt(900000);
            ticketId = "GVP-" + Year.now().getValue() + "-" + randomNum;
            attempts++;
        } while (complaintRepository.existsByTicketId(ticketId) && attempts < 20);
        return ticketId;
    }
}
