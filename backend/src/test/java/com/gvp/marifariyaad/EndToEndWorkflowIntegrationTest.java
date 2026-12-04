package com.gvp.marifariyaad;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.gvp.marifariyaad.entity.Department;
import com.gvp.marifariyaad.repository.DepartmentRepository;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.io.ByteArrayInputStream;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class EndToEndWorkflowIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private DepartmentRepository departmentRepository;

    @MockBean
    private JavaMailSender javaMailSender;

    private static final Pattern OTP_PATTERN = Pattern.compile("\\b(\\d{6})\\b");

    @Test
    void seededDepartmentsHaveExactlyOneAssignedAdminEach() {
        List<Department> departments = departmentRepository.findAllByOrderByDisplayOrderAsc();
        assertEquals(18, departments.size(), "Expected 18 official seeded departments");
        for (Department dept : departments) {
            assertNotNull(dept.getAdminUser(), "Department " + dept.getCode() + " must have 1 assigned admin");
        }
    }

    @Test
    void completeUserAndAdminWorkflow_endToEnd() throws Exception {
        // 1. Register a new user (invalid emails must be rejected; valid official email accepted)
        for (String badEmail : List.of(
                "vivek@gmail.com",
                "250160450054.gvp@gmail.com")) {
            mockMvc.perform(post("/api/auth/register")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(Map.of(
                                    "fullName", "Aarav Desai",
                                    "email", badEmail,
                                    "mobile", "9876543210",
                                    "gender", "Male",
                                    "password", "Secret@123",
                                    "confirmPassword", "Secret@123",
                                    "role", "Student",
                                    "department", "Computer Science Department"))))
                    .andExpect(status().isBadRequest());
        }

        String validEmail = "250160450054.gvp@gujaratvidyapith.org";
        Map<String, Object> registerPayload = Map.of(
                "fullName", "Aarav Desai",
                "email", validEmail,
                "mobile", "9876543210",
                "gender", "Male",
                "password", "Secret@123",
                "confirmPassword", "Secret@123",
                "role", "Student",
                "department", "Computer Science Department"
        );

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(registerPayload)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        String registrationOtp = extractLatestOtpSent();

        // 2. Verify registration OTP and obtain JWT
        MvcResult verifyResult = mockMvc.perform(post("/api/auth/verify-registration")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "email", validEmail,
                                "otp", registrationOtp))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andExpect(jsonPath("$.user.campusRole").value("Student"))
                .andReturn();

        JsonNode verifyJson = objectMapper.readTree(verifyResult.getResponse().getContentAsString());
        String userToken = verifyJson.get("token").asText();

        // 3. Protected endpoint without JWT must fail with 401
        mockMvc.perform(get("/api/complaints")
                        .header("X-Requested-With", "XMLHttpRequest"))
                .andExpect(status().isUnauthorized());

        // 4a. Descriptions with fewer than 50 words (10, 30, 49 words) must be rejected
        for (int count : List.of(10, 30, 49)) {
            String shortDesc = String.join(" ", java.util.Collections.nCopies(count, "word"));
            mockMvc.perform(multipart("/api/complaints")
                            .param("title", "Short description test")
                            .param("category", "cat_pani")
                            .param("locationType", "Academic Department")
                            .param("building", "Computer Science Block")
                            .param("departmentCode", "COMPUTER_SCIENCE")
                            .param("description", shortDesc)
                            .param("isEmergency", "false")
                            .header("Authorization", "Bearer " + userToken))
                    .andExpect(status().isBadRequest());
        }

        // 4b. Submit complaint with photo attachment (50+ words, isEmergency=false -> Normal)
        MockMultipartFile photo = new MockMultipartFile(
                "photo", "tap.jpg", "image/jpeg", new byte[]{10, 20, 30, 40});

        String fiftyWordsDesc = String.join(" ", java.util.Collections.nCopies(50, "water"));
        MvcResult submitResult = mockMvc.perform(multipart("/api/complaints")
                        .file(photo)
                        .param("title", "Broken water tap in lab")
                        .param("category", "cat_pani")
                        .param("categoryName", "Pani & Plumbing")
                        .param("locationType", "Academic Department")
                        .param("building", "Computer Science Block")
                        .param("floor", "1st Floor")
                        .param("room", "Lab 102")
                        .param("departmentCode", "COMPUTER_SCIENCE")
                        .param("description", fiftyWordsDesc)
                        .param("isEmergency", "false")
                        .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ticketId").isNotEmpty())
                .andExpect(jsonPath("$.status").value("Pending"))
                .andExpect(jsonPath("$.isEmergency").value(false))
                .andExpect(jsonPath("$.priority").value("Normal"))
                .andExpect(jsonPath("$.photoUrl").isNotEmpty())
                .andReturn();

        String ticketId = objectMapper.readTree(submitResult.getResponse().getContentAsString())
                .get("ticketId").asText();

        // 5. Normal user must be forbidden from admin endpoints
        mockMvc.perform(get("/api/complaints/admin/all")
                        .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/admin/users")
                        .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isForbidden());

        // 6. Login as Admin
        MvcResult adminLoginResult = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "username", "admin@gujaratvidyapith.org",
                                "password", "TestAdmin@123"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user.role").value("ADMIN"))
                .andReturn();

        String adminToken = objectMapper.readTree(adminLoginResult.getResponse().getContentAsString())
                .get("token").asText();

        // 7. Admin views all complaints & updates status
        mockMvc.perform(get("/api/complaints/admin/all")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].ticketId").value(ticketId));

        mockMvc.perform(put("/api/complaints/" + ticketId + "/status")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "status", "Resolved",
                                "assignedTo", "Rameshbhai Plumber",
                                "note", "Replaced faulty tap washer"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("Resolved"))
                .andExpect(jsonPath("$.assignedTo").value("Rameshbhai Plumber"));

        // 8. Admin exports Excel report and verify valid .xlsx
        MvcResult excelResult = mockMvc.perform(get("/api/complaints/admin/export/excel")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andReturn();

        byte[] xlsxBytes = excelResult.getResponse().getContentAsByteArray();
        try (Workbook wb = new XSSFWorkbook(new ByteArrayInputStream(xlsxBytes))) {
            assertEquals("Complaints", wb.getSheetAt(0).getSheetName());
            assertEquals(ticketId, wb.getSheetAt(0).getRow(1).getCell(0).getStringCellValue());
        }

        // 9. Original user verifies updated complaint status and timeline
        mockMvc.perform(get("/api/complaints/" + ticketId)
                        .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("Resolved"))
                .andExpect(jsonPath("$.timeline.length()").value(2));

        // 9b. Submit an emergency complaint (isEmergency=true -> Emergency)
        mockMvc.perform(multipart("/api/complaints")
                        .param("title", "Main electrical panel sparking")
                        .param("category", "cat_electric")
                        .param("categoryName", "Electric Work")
                        .param("locationType", "Academic Department")
                        .param("building", "Computer Science Block")
                        .param("departmentCode", "COMPUTER_SCIENCE")
                        .param("description", fiftyWordsDesc)
                        .param("isEmergency", "true")
                        .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.isEmergency").value(true))
                .andExpect(jsonPath("$.priority").value("Emergency"));

        // 10. Forgot password flow
        mockMvc.perform(post("/api/auth/forgot-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("email", validEmail))))
                .andExpect(status().isOk());

        String resetOtp = extractLatestOtpSent();
        mockMvc.perform(post("/api/auth/reset-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "email", validEmail,
                                "otp", resetOtp,
                                "newPassword", "NewSecret@456"))))
                .andExpect(status().isOk());

        // Login with new password succeeds
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "username", validEmail,
                                "password", "NewSecret@456"))))
                .andExpect(status().isOk());

        // 11. Department Admin Rule tests
        mockMvc.perform(post("/api/departments")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "code", "OTHER",
                                "nameEn", "Other Dept",
                                "nameGu", "અન્ય",
                                "nameHi", "अन्य",
                                "adminUserId", 1))))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/departments")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "code", "COMPUTER_SCIENCE",
                                "nameEn", "Dup CS",
                                "nameGu", "ડુપ",
                                "nameHi", "डुप",
                                "adminUserId", 1))))
                .andExpect(status().isBadRequest());

        // 12. Contact inquiry + Public stats + Admin users
        mockMvc.perform(post("/api/contact")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "fullName", "Aarav Desai",
                                "email", validEmail,
                                "phone", "9876543210",
                                "subject", "Water cooler query",
                                "message", "Please check cooler on 2nd floor"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        mockMvc.perform(get("/api/admin/contacts")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].subject").value("Water cooler query"));

        mockMvc.perform(get("/api/admin/users")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/public/stats"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.activeDepartments").value(18))
                .andExpect(jsonPath("$.resolvedComplaints").value(1));

        // 13. All public and protected Thymeleaf pages render properly
        for (String pubPage : List.of("/", "/about.html", "/faq.html", "/contact.html",
                "/departments.html", "/hostels.html", "/login.html", "/admin-login.html",
                "/register.html", "/forgot-password.html")) {
            mockMvc.perform(get(pubPage)).andExpect(status().isOk());
        }
        for (String userPage : List.of("/dashboard.html", "/complaint.html", "/track.html", "/profile.html")) {
            mockMvc.perform(get(userPage)).andExpect(status().is3xxRedirection());
            mockMvc.perform(get(userPage).header("Authorization", "Bearer " + userToken))
                    .andExpect(status().isOk());
        }
        mockMvc.perform(get("/admin-dashboard.html").header("Authorization", "Bearer " + userToken))
                .andExpect(status().is3xxRedirection());
        mockMvc.perform(get("/admin-dashboard.html").header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk());
    }

    private String extractLatestOtpSent() {
        ArgumentCaptor<SimpleMailMessage> captor = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(javaMailSender, atLeastOnce()).send(captor.capture());
        List<SimpleMailMessage> messages = captor.getAllValues();
        String text = messages.get(messages.size() - 1).getText();
        assertNotNull(text);
        Matcher m = OTP_PATTERN.matcher(text);
        assertTrue(m.find(), "OTP not found in email body");
        return m.group(1);
    }
}
