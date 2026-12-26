package com.campus360.controller;

import com.campus360.security.SecurityUtils;
import com.campus360.service.DocumentService;
import com.campus360.service.PortalService;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/public")
@Tag(name = "Applicant / Student / Alumni Portal", description = "Verified self-service portal endpoints")
public class PortalController {

    private final PortalService portalService;
    private final DocumentService documentService;

    public PortalController(PortalService portalService, DocumentService documentService) {
        this.portalService = portalService;
        this.documentService = documentService;
    }

    @PostMapping("/applicant/lookup")
    public Map<String, Object> lookup(@RequestBody Map<String, Object> body) {
        String email = SecurityUtils.requireVerifiedPortalEmail(str(body.get("email")));
        return portalService.applicantLookup(email);
    }

    @PostMapping("/applications")
    public ResponseEntity<Map<String, Object>> submitApplication(@RequestBody Map<String, Object> body) {
        String email = SecurityUtils.requireVerifiedPortalEmail(str(body.get("email")));
        return ResponseEntity.status(HttpStatus.CREATED).body(portalService.submitApplication(email, body));
    }

    @PostMapping(value = "/applications/{applicationId}/documents", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<Map<String, Object>> uploadApplicationDocument(
        @PathVariable Long applicationId,
        @RequestParam("file") MultipartFile file,
        @RequestParam("doc_type") String docType,
        @RequestParam(value = "label", required = false) String label
    ) {
        String email = SecurityUtils.requireVerifiedPortalEmail("");
        return ResponseEntity.status(HttpStatus.CREATED)
            .body(documentService.uploadApplicationDocument(file, applicationId, docType, label, email));
    }

    @PostMapping("/student/profile")
    public Map<String, Object> updateProfile(@RequestBody Map<String, Object> body) {
        String email = SecurityUtils.requireVerifiedPortalEmail(str(body.get("email")));
        return portalService.updateStudentProfile(email, body);
    }

    @PostMapping("/alumni/career-status")
    public Map<String, Object> updateCareerStatus(@RequestBody Map<String, Object> body) {
        String email = SecurityUtils.requireVerifiedPortalEmail(str(body.get("email")));
        return portalService.updateAlumniCareerStatus(email, body);
    }

    @PostMapping("/student/volunteering")
    public Map<String, Object> updateVolunteering(@RequestBody Map<String, Object> body) {
        String email = SecurityUtils.requireVerifiedPortalEmail(str(body.get("email")));
        return portalService.updateStudentVolunteering(email, str(body.get("volunteering_details")));
    }

    @PostMapping("/student/volunteering/opportunities")
    public List<Map<String, Object>> listOpportunities(@RequestBody Map<String, Object> body) {
        String email = SecurityUtils.requireVerifiedPortalEmail(str(body.get("email")));
        return portalService.listStudentVolunteerOpportunities(email);
    }

    @PostMapping("/student/volunteering/opportunities/join")
    public Map<String, Object> joinOpportunity(@RequestBody Map<String, Object> body) {
        String email = SecurityUtils.requireVerifiedPortalEmail(str(body.get("email")));
        Long oppId = Long.parseLong(String.valueOf(body.get("opportunity_id")));
        return portalService.joinVolunteerOpportunity(email, oppId);
    }

    @PostMapping("/student/volunteering/activities/list")
    public List<Map<String, Object>> listActivities(@RequestBody Map<String, Object> body) {
        String email = SecurityUtils.requireVerifiedPortalEmail(str(body.get("email")));
        return portalService.listStudentVolunteerActivities(email);
    }

    @PostMapping("/student/volunteering/activities")
    public ResponseEntity<Map<String, Object>> addActivity(@RequestBody Map<String, Object> body) {
        String email = SecurityUtils.requireVerifiedPortalEmail(str(body.get("email")));
        return ResponseEntity.status(HttpStatus.CREATED).body(portalService.addStudentVolunteerActivity(email, body));
    }

    @PostMapping(value = "/student/volunteering/activities/document", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<Map<String, Object>> uploadVolunteerDoc(@RequestParam("file") MultipartFile file) {
        String email = SecurityUtils.requireVerifiedPortalEmail("");
        return ResponseEntity.status(HttpStatus.CREATED).body(documentService.uploadVolunteerDocument(file, email));
    }

    private String str(Object o) { return o == null ? "" : String.valueOf(o); }
}
