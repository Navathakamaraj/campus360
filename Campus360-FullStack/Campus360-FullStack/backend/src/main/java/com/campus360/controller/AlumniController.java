package com.campus360.controller;

import com.campus360.dto.DomainDtos.*;
import com.campus360.service.AlumniService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/admin")
@Tag(name = "Alumni & Companies", description = "Alumni directory, registrations, career history, company normalization, and merge rules")
public class AlumniController {

    private final AlumniService alumniService;

    public AlumniController(AlumniService alumniService) {
        this.alumniService = alumniService;
    }

    @GetMapping("/alumni-registrations")
    public List<Map<String, Object>> listRegistrations(@RequestParam(name = "registration_status", required = false) String status) {
        return alumniService.listAlumniRegistrations(status);
    }

    @PostMapping("/alumni-registrations/{id}/review")
    public Map<String, Object> reviewRegistration(@PathVariable Long id, @Valid @RequestBody ReviewDecisionRequest req) {
        return alumniService.reviewAlumniRegistration(id, req.decision(), req.reason());
    }

    @GetMapping("/alumni")
    public List<Map<String, Object>> listAlumni(
        @RequestParam(required = false) String search,
        @RequestParam(required = false) String company,
        @RequestParam(name = "graduation_year", required = false) Integer graduationYear
    ) {
        return alumniService.listAlumni(search, company, graduationYear);
    }

    @GetMapping("/alumni/candidates")
    public List<Map<String, Object>> candidates(@RequestParam(required = false) String q) {
        return alumniService.listStudentsForAlumni(q);
    }

    @GetMapping("/alumni/{id}")
    public Map<String, Object> getAlumni(@PathVariable Long id) {
        return alumniService.getAlumni(id);
    }

    @PostMapping("/alumni")
    public ResponseEntity<Map<String, Object>> addAlumni(@RequestBody AddAlumniRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(alumniService.addAlumniFromStudent(req));
    }

    @PostMapping("/alumni/{id}/careers")
    public ResponseEntity<Map<String, Object>> addCareer(@PathVariable Long id, @RequestBody AddCareerRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(alumniService.addCareerEntry(id, req));
    }

    @GetMapping("/companies")
    public List<Map<String, Object>> listCompanies() {
        return alumniService.listCompanies();
    }

    @PostMapping("/companies/merge")
    public Map<String, Object> mergeCompanies(@Valid @RequestBody MergeCompaniesRequest req) {
        return alumniService.mergeCompanies(req.normalized_name());
    }

    @GetMapping("/companies/normalize")
    public Map<String, Object> normalize(@RequestParam String name) {
        return Map.of("normalized_name", alumniService.normalizePreview(name));
    }
}
