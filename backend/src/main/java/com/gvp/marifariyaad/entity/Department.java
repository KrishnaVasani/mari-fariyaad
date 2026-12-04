package com.gvp.marifariyaad.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * The single source of truth for the university's 18 official academic
 * departments (Requirement 2 - Official Department Master List).
 *
 * `code` is the stable identifier everything else (Complaint.departmentCode,
 * filters, reports, Excel exports) stores and joins on - never the display
 * name, which changes per language. English/Gujarati/Hindi names live here
 * together so the master list has exactly one home; main.js reads whichever
 * one matches the active language.
 *
 * "Other" is NOT a row in this table - it's a sentinel value
 * (Complaint.departmentCode = "OTHER") handled in ComplaintService, exactly
 * as the spec requires ("Other is a special selection option, not an
 * additional official department").
 */
@Entity
@Table(name = "departments")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Department {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Stable, never-translated identifier, e.g. "COMPUTER_SCIENCE". Never shown to users. */
    @Column(nullable = false, unique = true, length = 40)
    private String code;

    @Column(nullable = false, length = 150)
    private String nameEn;

    @Column(nullable = false, length = 150)
    private String nameGu;

    @Column(nullable = false, length = 150)
    private String nameHi;

    /** Controls dropdown/select ordering; matches the order in the spec (1-18). */
    @Column(nullable = false)
    private int displayOrder;

    /**
     * Soft-disable instead of deleting, so historical complaints that
     * reference a retired department keep working (Requirement 9:
     * "existing complaint records must not be deleted merely to simplify
     * migration"). An inactive department is excluded from the selectable
     * dropdown but a complaint already pointing at it still displays fine.
     */
    @Column(nullable = false)
    @Builder.Default
    private boolean active = true;

    /**
     * Every Department Head-level department has exactly one assigned ADMIN user.
     */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "admin_user_id")
    private User adminUser;

    @Column(name = "created_at", updatable = false)
    @Builder.Default
    private LocalDateTime createdAt = LocalDateTime.now();

    @PrePersist
    protected void onCreate() {
        if (this.createdAt == null) {
            this.createdAt = LocalDateTime.now();
        }
    }
}

