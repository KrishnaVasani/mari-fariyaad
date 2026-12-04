package com.gvp.marifariyaad.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class PublicStatsResponse {
    private long totalComplaints;
    private long resolvedComplaints;
    private long activeDepartments;
    private long campusHostels;
}

