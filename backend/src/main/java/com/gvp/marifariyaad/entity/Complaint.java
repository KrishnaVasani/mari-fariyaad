package com.gvp.marifariyaad.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@Entity
@Table(name = "complaints")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Complaint {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotBlank(message = "Ticket ID is required")
    @Size(max = 30, message = "Ticket ID cannot exceed 30 characters")
    @Column(nullable = false, unique = true, length = 30)
    private String ticketId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @NotBlank(message = "Complaint title is required")
    @Size(max = 255, message = "Title cannot exceed 255 characters")
    @Column(nullable = false, length = 255)
    private String title;

    @Column(nullable = false, length = 50)
    private String category;

    @Column(length = 150)
    private String categoryName;

    @Column(length = 50)
    private String locationType;

    @Column(length = 150)
    private String building;

    @Column(length = 50)
    private String floor;

    @Column(length = 50)
    private String room;

    /**
     * Legacy free-text department label.
     */
    @Column(length = 150)
    private String department;

    /**
     * Stable reference into the Department master list.
     */
    @Column(length = 40)
    private String departmentCode;

    /**
     * Required only when departmentCode = "OTHER".
     */
    @Column(columnDefinition = "TEXT")
    private String otherDepartmentDescription;

    @Column(length = 100)
    private String hostel;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String description;

    @Column(nullable = false, length = 20)
    private String priority;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    @Builder.Default
    private ComplaintStatus status = ComplaintStatus.Pending;

    @Column(length = 150)
    private String assignedTo;

    @Column(length = 255)
    private String photoPath;

    @Column(length = 255)
    private String photoOriginalName;

    @Column(length = 255)
    private String videoPath;

    @Column(length = 255)
    private String videoOriginalName;

    // Emergency complaint indicator
    @Column(nullable = false)
    @Builder.Default
    private Boolean isEmergency = false;

    // Complaint submission date and time
    @Column(name = "submitted_at")
    private LocalDateTime submittedAt;

    @OneToMany(
        mappedBy = "complaint",
        cascade = CascadeType.ALL,
        orphanRemoval = true,
        fetch = FetchType.LAZY
    )
    @Builder.Default
    @OrderBy("createdAt ASC")
    private List<ComplaintTimeline> timeline = new ArrayList<>();

    // Automatically set submission time
    @PrePersist
    protected void onCreate() {
        if (this.submittedAt == null) {
            this.submittedAt = LocalDateTime.now();
        }

        if (this.isEmergency == null) {
            this.isEmergency = false;
        }
    }
}