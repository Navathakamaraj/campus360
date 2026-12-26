package com.campus360.controller;

import com.campus360.dto.DomainDtos.*;
import com.campus360.dto.PageResponse;
import com.campus360.service.StudentLifecycleService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/admin")
@Tag(name = "Students, Events & Volunteering", description = "Active students, Maa ID lookup, graduation, person timeline, attendance, and volunteering")
public class StudentLifecycleController {

    private final StudentLifecycleService lifecycleService;

    public StudentLifecycleController(StudentLifecycleService lifecycleService) {
        this.lifecycleService = lifecycleService;
    }

    @GetMapping("/students")
    public PageResponse<Map<String, Object>> listStudents(
        @RequestParam(required = false) String search,
        @RequestParam(name = "enrollment_status", required = false) String enrollmentStatus,
        @RequestParam(required = false) String department,
        @RequestParam(required = false) String zone,
        @RequestParam(defaultValue = "1") int page,
        @RequestParam(defaultValue = "20") int pageSize
    ) {
        return lifecycleService.listStudents(search, enrollmentStatus, department, zone, page, pageSize);
    }

    @GetMapping("/students/by-maa-id")
    public Map<String, Object> lookupByMaaId(@RequestParam(name = "maa_id") String maaId) {
        return lifecycleService.lookupStudentByMaaId(maaId);
    }

    @PostMapping("/students/graduate")
    public Map<String, Object> graduate(@RequestBody GraduateStudentsRequest req) {
        return lifecycleService.graduateStudents(req);
    }

    @GetMapping("/persons")
    public List<Map<String, Object>> searchPersons(@RequestParam(required = false) String q) {
        return lifecycleService.searchPersons(q);
    }

    @GetMapping("/persons/{id}/timeline")
    public Map<String, Object> personTimeline(@PathVariable Long id) {
        return lifecycleService.getPersonTimeline(id);
    }

    @GetMapping("/college-events")
    public List<Map<String, Object>> listEvents() {
        return lifecycleService.listCollegeEvents();
    }

    @PostMapping("/college-events")
    public ResponseEntity<Map<String, Object>> createEvent(@Valid @RequestBody CreateCollegeEventRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(lifecycleService.createCollegeEvent(req));
    }

    @GetMapping("/college-events/{id}/attendance")
    public Map<String, Object> getAttendance(@PathVariable Long id) {
        return lifecycleService.getAttendance(id);
    }

    @PostMapping("/college-events/{id}/attendance")
    public Map<String, Object> markAttendance(@PathVariable Long id, @RequestBody MarkAttendanceRequest req) {
        return lifecycleService.markAttendance(id, req.marks());
    }

    @PostMapping("/college-events/{id}/attendance/qr")
    public Map<String, Object> markAttendanceQr(@PathVariable Long id, @Valid @RequestBody QrAttendanceRequest req) {
        return lifecycleService.markAttendanceByMaaId(id, req.maa_id());
    }

    @GetMapping("/volunteering")
    public Map<String, Object> getVolunteering() {
        return lifecycleService.getVolunteeringAdmin();
    }

    @PostMapping("/volunteering/opportunities")
    public ResponseEntity<Map<String, Object>> createOpportunity(@RequestBody CreateVolunteerOpportunityRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(lifecycleService.createVolunteerOpportunity(req));
    }

    @PostMapping("/volunteering/activities/{id}/review")
    public Map<String, Object> reviewActivity(@PathVariable Long id, @Valid @RequestBody ReviewDecisionRequest req) {
        return lifecycleService.reviewVolunteerActivity(id, req.decision(), req.reason());
    }
}
