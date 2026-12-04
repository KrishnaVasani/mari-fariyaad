package com.gvp.marifariyaad.service;

import com.gvp.marifariyaad.dto.ComplaintResponse;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class ExcelExportService {

    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    public byte[] exportComplaintsReport(List<ComplaintResponse> complaints) throws IOException {
        try (Workbook workbook = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            CellStyle headerStyle = createHeaderStyle(workbook);

            buildComplaintsSheet(workbook, headerStyle, complaints);
            buildSummarySheet(workbook, headerStyle, complaints);

            workbook.write(out);
            return out.toByteArray();
        }
    }

    private void buildComplaintsSheet(Workbook workbook, CellStyle headerStyle, List<ComplaintResponse> complaints) {
        Sheet sheet = workbook.createSheet("Complaints");
        String[] headers = {
                "Ticket ID", "Title", "Category", "Department", "Other Dept Info",
                "Location Type", "Building", "Floor", "Room", "Hostel",
                "Priority", "Status", "Assigned To", "Submitted By", "Email",
                "Mobile", "Campus Role", "Submitted At"
        };

        Row headerRow = sheet.createRow(0);
        for (int i = 0; i < headers.length; i++) {
            Cell cell = headerRow.createCell(i);
            cell.setCellValue(headers[i]);
            cell.setCellStyle(headerStyle);
        }

        int rowIdx = 1;
        for (ComplaintResponse c : complaints) {
            Row row = sheet.createRow(rowIdx++);
            row.createCell(0).setCellValue(safe(c.getTicketId()));
            row.createCell(1).setCellValue(safe(c.getTitle()));
            row.createCell(2).setCellValue(safe(c.getCategoryName() != null ? c.getCategoryName() : c.getCategory()));
            row.createCell(3).setCellValue(safe(c.getDepartment()));
            row.createCell(4).setCellValue(safe(c.getOtherDepartmentDescription()));
            row.createCell(5).setCellValue(safe(c.getLocationType()));
            row.createCell(6).setCellValue(safe(c.getBuilding()));
            row.createCell(7).setCellValue(safe(c.getFloor()));
            row.createCell(8).setCellValue(safe(c.getRoom()));
            row.createCell(9).setCellValue(safe(c.getHostel()));
            row.createCell(10).setCellValue(safe(c.getPriority()));
            row.createCell(11).setCellValue(safe(c.getStatus()));
            row.createCell(12).setCellValue(safe(c.getAssignedTo()));
            row.createCell(13).setCellValue(safe(c.getFullName()));
            row.createCell(14).setCellValue(safe(c.getEmail()));
            row.createCell(15).setCellValue(safe(c.getMobile()));
            row.createCell(16).setCellValue(safe(c.getCampusRole()));
            row.createCell(17).setCellValue(c.getSubmittedAt() != null ? c.getSubmittedAt().format(DATE_FORMATTER) : "");
        }

        for (int i = 0; i < headers.length; i++) {
            sheet.autoSizeColumn(i);
        }
    }

    private void buildSummarySheet(Workbook workbook, CellStyle headerStyle, List<ComplaintResponse> complaints) {
        Sheet sheet = workbook.createSheet("Summary");
        long total = complaints.size();
        long pending = complaints.stream().filter(c -> "Pending".equalsIgnoreCase(c.getStatus())).count();
        long assigned = complaints.stream().filter(c -> "Assigned".equalsIgnoreCase(c.getStatus())).count();
        long inProgress = complaints.stream().filter(c -> "In Progress".equalsIgnoreCase(c.getStatus())).count();
        long resolved = complaints.stream().filter(c -> "Resolved".equalsIgnoreCase(c.getStatus())).count();
        long rejected = complaints.stream().filter(c -> "Rejected".equalsIgnoreCase(c.getStatus())).count();
        double rate = total > 0 ? Math.round((resolved * 1000.0) / total) / 10.0 : 0.0;

        int rowIdx = 0;
        Row titleRow = sheet.createRow(rowIdx++);
        Cell metricHeader = titleRow.createCell(0);
        metricHeader.setCellValue("Summary Metric");
        metricHeader.setCellStyle(headerStyle);
        Cell valueHeader = titleRow.createCell(1);
        valueHeader.setCellValue("Count / Value");
        valueHeader.setCellStyle(headerStyle);

        rowIdx = addSummaryRow(sheet, rowIdx, "Total Complaints", total);
        rowIdx = addSummaryRow(sheet, rowIdx, "Pending", pending);
        rowIdx = addSummaryRow(sheet, rowIdx, "Assigned", assigned);
        rowIdx = addSummaryRow(sheet, rowIdx, "In Progress", inProgress);
        rowIdx = addSummaryRow(sheet, rowIdx, "Resolved", resolved);
        rowIdx = addSummaryRow(sheet, rowIdx, "Rejected", rejected);
        Row rateRow = sheet.createRow(rowIdx++);
        rateRow.createCell(0).setCellValue("Resolution Rate (%)");
        rateRow.createCell(1).setCellValue(rate + "%");

        rowIdx++;
        Row catHeaderRow = sheet.createRow(rowIdx++);
        Cell c0 = catHeaderRow.createCell(0);
        c0.setCellValue("Category");
        c0.setCellStyle(headerStyle);
        Cell c1 = catHeaderRow.createCell(1);
        c1.setCellValue("Complaints Count");
        c1.setCellStyle(headerStyle);

        Map<String, Long> byCategory = new LinkedHashMap<>();
        for (ComplaintResponse c : complaints) {
            String key = c.getCategoryName() != null && !c.getCategoryName().isBlank()
                    ? c.getCategoryName() : safe(c.getCategory());
            byCategory.merge(key.isEmpty() ? "Uncategorized" : key, 1L, Long::sum);
        }
        for (Map.Entry<String, Long> entry : byCategory.entrySet()) {
            rowIdx = addSummaryRow(sheet, rowIdx, entry.getKey(), entry.getValue());
        }

        rowIdx++;
        Row deptHeaderRow = sheet.createRow(rowIdx++);
        Cell d0 = deptHeaderRow.createCell(0);
        d0.setCellValue("Department / Location");
        d0.setCellStyle(headerStyle);
        Cell d1 = deptHeaderRow.createCell(1);
        d1.setCellValue("Complaints Count");
        d1.setCellStyle(headerStyle);

        Map<String, Long> byDept = new LinkedHashMap<>();
        for (ComplaintResponse c : complaints) {
            String key = c.getDepartment() != null && !c.getDepartment().isBlank()
                    ? c.getDepartment() : safe(c.getBuilding());
            byDept.merge(key.isEmpty() ? "General" : key, 1L, Long::sum);
        }
        for (Map.Entry<String, Long> entry : byDept.entrySet()) {
            rowIdx = addSummaryRow(sheet, rowIdx, entry.getKey(), entry.getValue());
        }

        sheet.autoSizeColumn(0);
        sheet.autoSizeColumn(1);
    }

    private int addSummaryRow(Sheet sheet, int rowIdx, String label, long count) {
        Row row = sheet.createRow(rowIdx++);
        row.createCell(0).setCellValue(label);
        row.createCell(1).setCellValue(count);
        return rowIdx;
    }

    private CellStyle createHeaderStyle(Workbook workbook) {
        CellStyle style = workbook.createCellStyle();
        Font font = workbook.createFont();
        font.setBold(true);
        font.setColor(IndexedColors.WHITE.getIndex());
        style.setFont(font);
        style.setFillForegroundColor(IndexedColors.BROWN.getIndex());
        style.setFillPattern(FillPatternType.SOLID_FOREGROUND);
        return style;
    }

    private String safe(String val) {
        return val == null ? "" : val;
    }
}

