package com.campus360;

import com.campus360.entity.AdmissionCycle;
import com.campus360.entity.EmailOtp;
import com.campus360.repository.AdmissionCycleRepository;
import com.campus360.repository.EmailOtpRepository;
import com.campus360.service.EmailService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class Campus360IntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private AdmissionCycleRepository cycleRepository;
    @Autowired private EmailOtpRepository otpRepository;
    @Autowired private PasswordEncoder passwordEncoder;

    @MockitoBean private EmailService emailService;

    @BeforeEach
    void setUp() {
        doNothing().when(emailService).sendOtpEmail(anyString(), anyString(), anyInt());
        doNothing().when(emailService).sendApplicationConfirmation(any());
        when(emailService.sendApplicationStatusUpdate(any(EmailService.StatusUpdateEmail.class))).thenReturn(true);
    }

    @Test
    void fullStackAuthApplicationDocumentPreviewAndReplayFlow() throws Exception {
        // 1. Unauthorized admin access rejected
        mockMvc.perform(get("/admin/dashboard")).andExpect(status().isUnauthorized());

        // 2. Staff login with BCrypt bootstrap admin
        MvcResult loginRes = mockMvc.perform(post("/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"admin@maatram.org\",\"password\":\"TestAdminPassword123!\"}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.token").isNotEmpty())
            .andExpect(jsonPath("$.user.name").value("Admin 1"))
            .andReturn();
        String staffToken = objectMapper.readTree(loginRes.getResponse().getContentAsString()).get("token").asText();

        // 3. Create OPEN admission cycle
        if (cycleRepository.findFirstByStatusOrderByIdDesc("OPEN").isEmpty()) {
            AdmissionCycle c = new AdmissionCycle();
            c.setCycleName("2026-27 Intake");
            c.setAcademicYear("2026-27");
            c.setStartDate(LocalDate.now().minusDays(10));
            c.setEndDate(LocalDate.now().plusDays(30));
            c.setStatus("OPEN");
            cycleRepository.save(c);
        }

        // 4. Verify OTP portal authentication (never exposes code in response)
        String applicantEmail = "asha.test@example.org";
        EmailOtp otp = new EmailOtp();
        otp.setEmail(applicantEmail);
        otp.setOtpHash(passwordEncoder.encode("123456"));
        otp.setExpiresAt(Instant.now().plus(5, ChronoUnit.MINUTES));
        otp.setAttempts(0);
        otp.setUsed(false);
        otpRepository.save(otp);

        MvcResult verifyRes = mockMvc.perform(post("/public/applicant/verify-otp")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + applicantEmail + "\",\"code\":\"123456\"}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.verified").value(true))
            .andExpect(jsonPath("$.token").isNotEmpty())
            .andReturn();
        String portalToken = objectMapper.readTree(verifyRes.getResponse().getContentAsString()).get("token").asText();

        // 5. Submit real application through portal JWT
        String appPayload = """
            {
              "email": "%s",
              "first_name": "Asha",
              "last_name": "Devi",
              "phone": "9876543210",
              "date_of_birth": "2007-05-10",
              "gender": "Female",
              "district": "Chennai",
              "school_10": "Govt High School",
              "school_12": "Govt Hr Sec School",
              "marks_10": 92,
              "marks_12": 95,
              "preferred_course": "Engineering",
              "father_name": "Ravi Kumar",
              "father_job": "Driver",
              "mother_name": "Latha Devi",
              "mother_job": "Tailor",
              "siblings_count": 0,
              "siblings": [],
              "family_income": 120000,
              "referral_source": "School",
              "referral_name": "Principal",
              "referral_phone": "9876500000",
              "documents": [
                {"doc_type":"aadhaar","label":"Aadhaar","file_name":"a.pdf","content_type":"application/pdf","file_size":1000},
                {"doc_type":"income_certificate","label":"Income","file_name":"i.pdf","content_type":"application/pdf","file_size":1000},
                {"doc_type":"marksheet_10","label":"10th","file_name":"m10.pdf","content_type":"application/pdf","file_size":1000},
                {"doc_type":"marksheet_12","label":"12th","file_name":"m12.pdf","content_type":"application/pdf","file_size":1000},
                {"doc_type":"student_photo","label":"Photo","file_name":"p.png","content_type":"image/png","file_size":1000}
              ]
            }
            """.formatted(applicantEmail);

        MvcResult appRes = mockMvc.perform(post("/public/applications")
                .header("Authorization", "Bearer " + portalToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(appPayload))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.application_number").isNotEmpty())
            .andExpect(jsonPath("$.status").value("SUBMITTED"))
            .andReturn();
        JsonNode appJson = objectMapper.readTree(appRes.getResponse().getContentAsString());
        long appId = appJson.get("id").asLong();

        // 6. Upload a real PDF and verify inline preview disposition
        byte[] pdfBytes = "%PDF-1.4\n1 0 obj << >> endobj\ntrailer << >>\n%%EOF\n".getBytes(StandardCharsets.UTF_8);
        MockMultipartFile pdfFile = new MockMultipartFile("file", "marksheet.pdf", "application/pdf", pdfBytes);
        MvcResult uploadRes = mockMvc.perform(multipart("/public/applications/" + appId + "/documents")
                .file(pdfFile)
                .param("doc_type", "marksheet_12")
                .param("label", "12th mark sheet")
                .header("Authorization", "Bearer " + portalToken))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.upload_status").value("UPLOADED"))
            .andReturn();
        long docId = objectMapper.readTree(uploadRes.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(get("/documents/" + docId + "/preview")
                .header("Authorization", "Bearer " + staffToken))
            .andExpect(status().isOk())
            .andExpect(header().string("Content-Type", "application/pdf"))
            .andExpect(header().string("Content-Disposition", org.hamcrest.Matchers.startsWith("inline;")));

        // 7. Reject mismatched applicant accessing another email
        mockMvc.perform(post("/public/applicant/lookup")
                .header("Authorization", "Bearer " + portalToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"other@example.org\"}"))
            .andExpect(status().isForbidden());

        // 8. Admin event replay is idempotent
        MvcResult replay1 = mockMvc.perform(post("/admin/events/replay")
                .header("Authorization", "Bearer " + staffToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"consumer_name\":\"email_notifier\",\"mode\":\"start\"}"))
            .andExpect(status().isOk())
            .andReturn();
        int processedFirst = objectMapper.readTree(replay1.getResponse().getContentAsString()).get("processed").asInt();
        assertThat(processedFirst).isGreaterThan(0);

        mockMvc.perform(post("/admin/events/replay")
                .header("Authorization", "Bearer " + staffToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"consumer_name\":\"email_notifier\",\"mode\":\"start\"}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.processed").value(0));

        // 9. Staff status update (including rejection without reason) triggers email notification post-commit
        mockMvc.perform(post("/admin/applications/bulk-status")
                .header("Authorization", "Bearer " + staffToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"ids\":[" + appId + "],\"to_status\":\"REJECTED\",\"reason\":null}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.updated").value(1))
            .andExpect(jsonPath("$.emails_sent").value(1))
            .andExpect(jsonPath("$.emails_failed").value(0));
        verify(emailService).sendApplicationStatusUpdate(org.mockito.ArgumentMatchers.argThat(n ->
            n.applicationId().equals(appId)
                && n.recipientEmail().equals(applicantEmail)
                && n.toStatus().equals("REJECTED")
                && n.reason() == null
        ));

        // 10. Dashboard returns live metrics
        mockMvc.perform(get("/admin/dashboard")
                .header("Authorization", "Bearer " + staffToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.counts.applicationsOpenCycle").value(1));
    }
}
