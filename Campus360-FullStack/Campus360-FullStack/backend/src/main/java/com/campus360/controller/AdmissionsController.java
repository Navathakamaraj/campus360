package com.campus360.controller;

import com.campus360.dto.DomainDtos.*;
import com.campus360.dto.PageResponse;
import com.campus360.service.AdmissionsService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/admin")
@Tag(name = "Admissions & Dashboard", description = "Dashboard metrics, admission cycles, applications, bulk actions, CSV import, and document review")
public class AdmissionsController {

    private final AdmissionsService admissionsService;

    public AdmissionsController(AdmissionsService admissionsService) {
        this.admissionsService = admissionsService;
    }

    @GetMapping("/dashboard")
    public Map<String, Object> dashboard() {
        return admissionsService.getDashboard();
    }

    @GetMapping("/cycles")
    public List<Map<String, Object>> listCycles() {
        return admissionsService.listCycles();
    }

    @PostMapping("/cycles")
    public ResponseEntity<Map<String, Object>> createCycle(@Valid @RequestBody CreateCycleRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(admissionsService.createCycle(req));
    }

    @PatchMapping("/cycles/{id}")
    public Map<String, Object> updateCycleStatus(@PathVariable Long id, @Valid @RequestBody UpdateCycleStatusRequest req) {
        return admissionsService.updateCycleStatus(id, req.status());
    }

    @GetMapping("/cycles/compare")
    public List<Map<String, Object>> compareCycles() {
        return admissionsService.compareCycles();
    }

    @GetMapping("/applications")
    public PageResponse<Map<String, Object>> listApplications(
        @RequestParam(name = "cycle_id", required = false) Long cycleId,
        @RequestParam(required = false) String status,
        @RequestParam(required = false) String district,
        @RequestParam(required = false) String search,
        @RequestParam(defaultValue = "1") int page,
        @RequestParam(defaultValue = "20") int pageSize
    ) {
        return admissionsService.listApplications(cycleId, status, district, search, page, pageSize);
    }

    @GetMapping("/applications/ids")
    public List<Long> listApplicationIds(
        @RequestParam(name = "cycle_id", required = false) Long cycleId,
        @RequestParam(required = false) String status,
        @RequestParam(required = false) String district,
        @RequestParam(required = false) String search
    ) {
        return admissionsService.listApplicationIds(cycleId, status, district, search);
    }

    @GetMapping("/applications/rejected")
    public Map<String, Object> listRejected(
        @RequestParam(name = "cycle_id", required = false) Long cycleId,
        @RequestParam(required = false) String search,
        @RequestParam(defaultValue = "1") int page,
        @RequestParam(defaultValue = "20") int pageSize
    ) {
        return admissionsService.listRejected(cycleId, search, page, pageSize);
    }

    @GetMapping("/applications/{id}")
    public Map<String, Object> getApplication(@PathVariable Long id) {
        return admissionsService.getApplication(id);
    }

    @PostMapping("/applications/bulk-status")
    public Map<String, Object> bulkStatus(@RequestBody BulkStatusRequest req) {
        return admissionsService.bulkUpdateStatus(req);
    }

    @PostMapping("/applications/import-status")
    public Map<String, Object> importStatus(@RequestBody ImportStatusRequest req) {
        return admissionsService.importStatus(req);
    }

    @PostMapping("/applications/{applicationId}/documents/{documentId}/review")
    public Map<String, Object> reviewDocument(
        @PathVariable Long applicationId,
        @PathVariable Long documentId,
        @Valid @RequestBody DocumentReviewRequest req
    ) {
        return admissionsService.reviewDocument(applicationId, documentId, req.decision(), req.reason());
    }
}
