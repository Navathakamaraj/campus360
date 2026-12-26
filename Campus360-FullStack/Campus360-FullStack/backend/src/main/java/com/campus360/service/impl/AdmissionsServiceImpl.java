package com.campus360.service.impl;

import com.campus360.dto.DomainDtos.*;
import com.campus360.dto.PageResponse;
import com.campus360.entity.*;
import com.campus360.exception.BusinessRuleException;
import com.campus360.exception.ConflictException;
import com.campus360.exception.ResourceNotFoundException;
import com.campus360.mapper.DomainMapper;
import com.campus360.repository.*;
import com.campus360.security.AuthenticatedPrincipal;
import com.campus360.security.SecurityUtils;
import com.campus360.service.AdmissionsService;
import com.campus360.service.DomainEventService;
import com.campus360.service.EmailService;
import com.campus360.util.ApplicationTransitions;
import com.campus360.util.MaaIdGenerator;
import com.campus360.validation.ValidationUtils;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Instant;
import java.time.LocalDate;
import java.util.*;

@Service
public class AdmissionsServiceImpl implements AdmissionsService {

    private final AdmissionCycleRepository cycleRepository;
    private final ApplicationRepository applicationRepository;
    private final PersonRepository personRepository;
    private final StudentRepository studentRepository;
    private final AlumniRepository alumniRepository;
    private final DocumentRepository documentRepository;
    private final DomainEventRepository domainEventRepository;
    private final UserRepository userRepository;
    private final DomainEventService eventService;
    private final EmailService emailService;
    private final DomainMapper mapper;
    private final TransactionTemplate transactionTemplate;

    public AdmissionsServiceImpl(
        AdmissionCycleRepository cycleRepository,
        ApplicationRepository applicationRepository,
        PersonRepository personRepository,
        StudentRepository studentRepository,
        AlumniRepository alumniRepository,
        DocumentRepository documentRepository,
        DomainEventRepository domainEventRepository,
        UserRepository userRepository,
        DomainEventService eventService,
        EmailService emailService,
        DomainMapper mapper,
        PlatformTransactionManager transactionManager
    ) {
        this.cycleRepository = cycleRepository;
        this.applicationRepository = applicationRepository;
        this.personRepository = personRepository;
        this.studentRepository = studentRepository;
        this.alumniRepository = alumniRepository;
        this.documentRepository = documentRepository;
        this.domainEventRepository = domainEventRepository;
        this.userRepository = userRepository;
        this.eventService = eventService;
        this.emailService = emailService;
        this.mapper = mapper;
        this.transactionTemplate = new TransactionTemplate(transactionManager);
    }

    @Override
    @Transactional(readOnly = true)
    public Map<String, Object> getDashboard() {
        AdmissionCycle open = cycleRepository.findFirstByStatusOrderByIdDesc("OPEN").orElse(null);
        long openAppsCount = 0;
        long rejectedOpen = 0;
        Map<String, Long> byStatus = new LinkedHashMap<>();
        if (open != null) {
            List<Application> openApps = applicationRepository.search(open.getId(), null, null, null, PageRequest.of(0, 100000)).getContent();
            openAppsCount = openApps.size();
            for (Application a : openApps) {
                byStatus.merge(a.getStatus(), 1L, Long::sum);
                if ("REJECTED".equals(a.getStatus())) rejectedOpen++;
            }
        }
        Map<String, Object> counts = new LinkedHashMap<>();
        counts.put("persons", personRepository.count());
        counts.put("applicationsOpenCycle", openAppsCount);
        counts.put("activeStudents", studentRepository.countByEnrollmentStatus("ACTIVE"));
        counts.put("alumni", alumniRepository.count());
        counts.put("rejectedOpenCycle", rejectedOpen);
        counts.put("events", domainEventRepository.count());

        Map<String, Object> res = new LinkedHashMap<>();
        res.put("openCycle", open != null ? mapper.toCycleMap(open) : null);
        res.put("counts", counts);
        res.put("byStatus", byStatus);
        res.put("recentEvents", domainEventRepository.findTop8ByOrderByIdDesc().stream().map(mapper::toDomainEventMap).toList());
        return res;
    }

    @Override
    @Transactional(readOnly = true)
    public List<Map<String, Object>> listCycles() {
        return cycleRepository.findAllByOrderByIdDesc().stream().map(mapper::toCycleMap).toList();
    }

    @Override
    @Transactional
    public Map<String, Object> createCycle(CreateCycleRequest req) {
        if (!req.end_date().isAfter(req.start_date())) {
            throw new BusinessRuleException("End date must be after start date");
        }
        if (cycleRepository.existsByAcademicYear(req.academic_year().trim())) {
            throw new ConflictException("A cycle for this academic year already exists");
        }
        String status = (req.status() == null || req.status().isBlank()) ? "UPCOMING" : req.status().trim().toUpperCase();
        if ("OPEN".equals(status) && cycleRepository.findFirstByStatusOrderByIdDesc("OPEN").isPresent()) {
            throw new ConflictException("Close the current open cycle first");
        }
        AdmissionCycle cycle = new AdmissionCycle();
        cycle.setCycleName(req.cycle_name().trim());
        cycle.setAcademicYear(req.academic_year().trim());
        cycle.setStartDate(req.start_date());
        cycle.setEndDate(req.end_date());
        cycle.setStatus(status);
        cycle = cycleRepository.save(cycle);
        eventService.emit("admission_cycle", cycle.getId(), "CYCLE_CREATED", Map.of("cycle_name", cycle.getCycleName()));
        return mapper.toCycleMap(cycle);
    }

    @Override
    @Transactional
    public Map<String, Object> updateCycleStatus(Long id, String rawStatus) {
        AdmissionCycle cycle = cycleRepository.findById(id)
            .orElseThrow(() -> new ResourceNotFoundException("Cycle not found"));
        String status = rawStatus == null ? "" : rawStatus.trim().toUpperCase();
        if (!List.of("UPCOMING", "OPEN", "CLOSED").contains(status)) {
            throw new BusinessRuleException("Invalid cycle status");
        }
        if ("OPEN".equals(status) && cycleRepository.existsByStatusAndIdNot("OPEN", id)) {
            throw new ConflictException("Close the current open cycle first");
        }
        String from = cycle.getStatus();
        cycle.setStatus(status);
        cycleRepository.save(cycle);
        eventService.emit("admission_cycle", id, "CYCLE_STATUS_CHANGED", Map.of("from", from, "to", status));
        return mapper.toCycleMap(cycle);
    }

    @Override
    @Transactional(readOnly = true)
    public List<Map<String, Object>> compareCycles() {
        return cycleRepository.findAllByOrderByIdDesc().stream().map(c -> {
            long total = applicationRepository.countByCycleId(c.getId());
            long submitted = applicationRepository.countByCycleIdAndStatusNot(c.getId(), "DRAFT");
            long shortlisted = applicationRepository.countByCycleIdAndStatus(c.getId(), "SHORTLISTED");
            long selected = applicationRepository.countByCycleIdAndStatus(c.getId(), "SELECTED");
            long rejected = applicationRepository.countByCycleIdAndStatus(c.getId(), "REJECTED");
            double rate = submitted > 0 ? Math.round((selected * 1000.0) / submitted) / 10.0 : 0.0;

            Map<String, Object> m = new LinkedHashMap<>();
            m.put("cycle_id", c.getId());
            m.put("cycle_name", c.getCycleName());
            m.put("academic_year", c.getAcademicYear());
            m.put("total", total);
            m.put("submitted", submitted);
            m.put("shortlisted", shortlisted);
            m.put("selected", selected);
            m.put("rejected", rejected);
            m.put("selection_rate", rate);
            return m;
        }).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<Map<String, Object>> listApplications(Long cycleId, String status, String district, String search, int page, int pageSize) {
        int safePage = Math.max(1, page);
        int safeSize = Math.min(200, Math.max(1, pageSize));
        Page<Application> res = applicationRepository.search(cycleId, status, district, search, PageRequest.of(safePage - 1, safeSize));
        List<Map<String, Object>> items = res.getContent().stream().map(this::toApplicationSummary).toList();
        return new PageResponse<>(items, res.getTotalElements(), safePage, safeSize);
    }

    @Override
    @Transactional(readOnly = true)
    public List<Long> listApplicationIds(Long cycleId, String status, String district, String search) {
        return applicationRepository.findMatchingIds(cycleId, status, district, search);
    }

    @Override
    @Transactional(readOnly = true)
    public Map<String, Object> getApplication(Long id) {
        Application a = applicationRepository.findDetailedById(id)
            .orElseThrow(() -> new ResourceNotFoundException("Application not found"));
        List<Document> docs = documentRepository.findByApplicationIdOrderByIdAsc(a.getId());
        Student st = studentRepository.findByApplicationId(a.getId()).orElse(null);
        List<DomainEvent> historyEvents = domainEventRepository.findByAggregateTypeAndAggregateIdOrderByIdAsc("application", a.getId());

        Map<Long, String> userNames = new HashMap<>();
        userRepository.findAll().forEach(u -> userNames.put(u.getId(), u.getName()));

        List<Map<String, Object>> history = historyEvents.stream().map(ev -> {
            Map<String, Object> em = mapper.toDomainEventMap(ev);
            Map<String, Object> ed = new LinkedHashMap<>(ev.getEventData());
            Object changedBy = ed.get("changed_by");
            if (changedBy instanceof Number num && !ed.containsKey("changed_by_name")) {
                String name = userNames.get(num.longValue());
                if (name != null) ed.put("changed_by_name", name);
            }
            em.put("event_data", ed);
            return em;
        }).toList();

        Map<String, Object> m = toApplicationSummary(a);
        m.put("person", mapper.toPersonMap(a.getPerson()));
        m.put("cycle", mapper.toCycleMap(a.getCycle()));
        m.put("documents", docs.stream().map(mapper::toDocumentMap).toList());
        m.put("student", st != null ? mapper.toStudentMap(st, 0) : null);
        m.put("reviewer", a.getReviewedBy() != null ? a.getReviewedBy().getName() : null);
        m.put("history", history);
        m.put("allowed", ApplicationTransitions.allowedFrom(a.getStatus()));
        return m;
    }

    @Override
    public Map<String, Object> bulkUpdateStatus(BulkStatusRequest req) {
        if (req.ids() == null || req.ids().isEmpty()) {
            throw new BusinessRuleException("Select at least one application");
        }
        String toStatus = req.to_status() == null ? "" : req.to_status().trim().toUpperCase();
        String reason = req.reason() == null ? "" : req.reason().trim();
        AuthenticatedPrincipal staff = SecurityUtils.requireStaff();

        List<EmailService.StatusUpdateEmail> notifications = new ArrayList<>();
        Map<String, Object> res = transactionTemplate.execute(status -> {
            User staffUser = staff.getUserId() != null ? userRepository.findById(staff.getUserId()).orElse(null) : null;
            int updated = 0;
            int skipped = 0;
            List<Map<String, Object>> errors = new ArrayList<>();

            for (Long id : req.ids()) {
                Application a = applicationRepository.findDetailedById(id).orElse(null);
                if (a == null) {
                    errors.add(Map.of("id", id, "error", "Not found"));
                    continue;
                }
                if (toStatus.equals(a.getStatus())) {
                    skipped++;
                    continue;
                }
                String error = transitionSingle(a, toStatus, reason, staff, staffUser, null, notifications);
                if (error != null) {
                    Map<String, Object> err = new LinkedHashMap<>();
                    err.put("id", a.getId());
                    err.put("application_number", a.getApplicationNumber());
                    err.put("error", error);
                    errors.add(err);
                } else {
                    updated++;
                }
            }
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("updated", updated);
            out.put("skipped", skipped);
            out.put("errors", errors);
            return out;
        });

        appendEmailResults(res, dispatchStatusEmails(notifications));
        return res;
    }

    @Override
    public Map<String, Object> importStatus(ImportStatusRequest req) {
        String toStatus = req.to_status() == null ? "" : req.to_status().trim().toUpperCase();
        if (!List.of("UNDER_REVIEW", "SHORTLISTED", "SELECTED", "REJECTED").contains(toStatus)) {
            throw new BusinessRuleException("Choose a status");
        }
        if (req.rows() == null || req.rows().isEmpty()) {
            throw new BusinessRuleException("The file has no application rows");
        }
        AuthenticatedPrincipal staff = SecurityUtils.requireStaff();

        List<EmailService.StatusUpdateEmail> notifications = new ArrayList<>();
        Map<String, Object> res = transactionTemplate.execute(status -> {
            User staffUser = staff.getUserId() != null ? userRepository.findById(staff.getUserId()).orElse(null) : null;
            int updated = 0;
            int skipped = 0;
            List<Map<String, Object>> notFound = new ArrayList<>();
            List<Map<String, Object>> errors = new ArrayList<>();
            Set<String> seen = new HashSet<>();

            for (ImportStatusRow row : req.rows()) {
                int line = row.line() != null ? row.line() : 0;
                String appNo = row.application_number() == null ? "" : row.application_number().trim().toUpperCase();
                if (appNo.isEmpty()) {
                    errors.add(Map.of("line", line, "application_number", "(blank)", "error", "Missing application number"));
                    continue;
                }
                if (!seen.add(appNo)) {
                    skipped++;
                    continue;
                }
                Application a = applicationRepository.findByApplicationNumberIgnoreCase(appNo).orElse(null);
                if (a == null) {
                    notFound.add(Map.of("line", line, "application_number", appNo));
                    continue;
                }
                String why = (row.reason() != null && !row.reason().isBlank())
                    ? row.reason().trim()
                    : (req.default_reason() == null ? "" : req.default_reason().trim());
                if (toStatus.equals(a.getStatus())) {
                    skipped++;
                    continue;
                }
                String err = transitionSingle(a, toStatus, why, staff, staffUser, "csv_import", notifications);
                if (err != null) {
                    errors.add(Map.of("line", line, "application_number", appNo, "error", err));
                } else {
                    updated++;
                }
            }

            Map<String, Object> out = new LinkedHashMap<>();
            out.put("total", req.rows().size());
            out.put("updated", updated);
            out.put("skipped", skipped);
            out.put("not_found", notFound);
            out.put("errors", errors);
            return out;
        });

        appendEmailResults(res, dispatchStatusEmails(notifications));
        return res;
    }

    @Override
    @Transactional(readOnly = true)
    public Map<String, Object> listRejected(Long cycleId, String search, int page, int pageSize) {
        int safePage = Math.max(1, page);
        int safeSize = Math.min(200, Math.max(1, pageSize));
        List<Application> rejected = applicationRepository.findByStatusOrderByUpdatedAtDesc("REJECTED");
        if (cycleId != null) {
            rejected = rejected.stream().filter(a -> cycleId.equals(a.getCycle().getId())).toList();
        }
        String q = search == null ? "" : search.trim().toLowerCase();
        Map<String, Long> reasons = new LinkedHashMap<>();
        List<Map<String, Object>> rows = new ArrayList<>();

        for (Application a : rejected) {
            List<DomainEvent> evs = domainEventRepository.findByAggregateTypeAndAggregateIdOrderByIdAsc("application", a.getId());
            DomainEvent rejEv = null;
            for (int i = evs.size() - 1; i >= 0; i--) {
                if ("APPLICATION_STATUS_CHANGED".equals(evs.get(i).getEventType())
                    && "REJECTED".equals(evs.get(i).getEventData().get("to"))) {
                    rejEv = evs.get(i);
                    break;
                }
            }
            String reason = a.getStatusReason() != null && !a.getStatusReason().isBlank()
                ? a.getStatusReason()
                : (rejEv != null && rejEv.getEventData().get("reason") != null ? String.valueOf(rejEv.getEventData().get("reason")) : "-");
            String from = rejEv != null && rejEv.getEventData().get("from") != null ? String.valueOf(rejEv.getEventData().get("from")) : "-";
            String rejectedAt = rejEv != null ? rejEv.getOccurredAt().toString() : (a.getUpdatedAt() != null ? a.getUpdatedAt().toString() : null);

            Map<String, Object> row = toApplicationSummary(a);
            row.put("reason", reason);
            row.put("rejected_from", from);
            row.put("rejected_at", rejectedAt);
            row.put("cycle_name", a.getCycle().getCycleName());

            if (!q.isEmpty()) {
                String haystack = (row.get("applicant_name") + " " + a.getApplicationNumber() + " " + a.getPerson().getEmail() + " " + reason).toLowerCase();
                if (!haystack.contains(q)) continue;
            }
            rows.add(row);
            reasons.merge(reason, 1L, Long::sum);
        }

        int fromIdx = Math.min(rows.size(), (safePage - 1) * safeSize);
        int toIdx = Math.min(rows.size(), fromIdx + safeSize);
        Map<String, Object> res = new LinkedHashMap<>();
        res.put("items", rows.subList(fromIdx, toIdx));
        res.put("total", rows.size());
        res.put("page", safePage);
        res.put("pageSize", safeSize);
        res.put("reasons", reasons);
        return res;
    }

    @Override
    @Transactional
    public Map<String, Object> reviewDocument(Long applicationId, Long documentId, String rawDecision, String rawReason) {
        Application app = applicationRepository.findById(applicationId)
            .orElseThrow(() -> new ResourceNotFoundException("Application document not found"));
        Document doc = documentRepository.findByIdAndApplicationId(documentId, applicationId)
            .orElseThrow(() -> new ResourceNotFoundException("Application document not found"));
        String decision = rawDecision == null ? "" : rawDecision.trim().toUpperCase();
        if (!List.of("VERIFIED", "REJECTED").contains(decision)) {
            throw new BusinessRuleException("Choose a valid document review decision");
        }
        String reason = rawReason == null ? "" : rawReason.trim();
        if ("REJECTED".equals(decision) && !ValidationUtils.isValidText(reason, 1, 300)) {
            throw new BusinessRuleException("Enter a valid reason of up to 300 characters");
        }
        AuthenticatedPrincipal staff = SecurityUtils.requireStaff();
        User staffUser = staff.getUserId() != null ? userRepository.findById(staff.getUserId()).orElse(null) : null;

        doc.setReviewStatus(decision);
        doc.setReviewReason("REJECTED".equals(decision) ? reason : null);
        doc.setReviewedAt(Instant.now());
        doc.setReviewedBy(staffUser);
        doc = documentRepository.save(doc);

        Map<String, Object> eventData = new LinkedHashMap<>();
        eventData.put("application_id", app.getId());
        eventData.put("document_type", doc.getDocType());
        eventData.put("reason", doc.getReviewReason());
        eventData.put("changed_by", staff.getUserId());
        eventService.emit("document", doc.getId(), "VERIFIED".equals(decision) ? "DOCUMENT_VERIFIED" : "DOCUMENT_REJECTED", eventData);
        return mapper.toDocumentMap(doc);
    }

    private String transitionSingle(
        Application a,
        String toStatus,
        String reason,
        AuthenticatedPrincipal staff,
        User staffUser,
        String via,
        List<EmailService.StatusUpdateEmail> pendingNotifications
    ) {
        if (!ApplicationTransitions.canTransition(a.getStatus(), toStatus)) {
            return "Cannot move " + a.getStatus() + " to " + toStatus;
        }
        if ("SELECTED".equals(toStatus)) {
            List<Document> docs = documentRepository.findByApplicationIdOrderByIdAsc(a.getId());
            boolean hasRequiredDocsMeta = a.getApplicationData().get("documents") instanceof List<?> list && !list.isEmpty();
            if (hasRequiredDocsMeta || docs.stream().anyMatch(d -> d.getDocType() != null)) {
                for (String reqType : ValidationUtils.REQUIRED_APPLICATION_DOC_TYPES) {
                    boolean verified = docs.stream().anyMatch(d -> reqType.equals(d.getDocType()) && "VERIFIED".equals(d.getReviewStatus()));
                    if (!verified) {
                        return "Verify all required documents before selecting";
                    }
                }
            }
        }

        String from = a.getStatus();
        a.setStatus(toStatus);
        a.setStatusReason(reason.isEmpty() ? null : reason);
        a.setReviewedBy(staffUser);
        applicationRepository.save(a);

        Map<String, Object> eventData = new LinkedHashMap<>();
        eventData.put("from", from);
        eventData.put("to", toStatus);
        eventData.put("reason", reason.isEmpty() ? null : reason);
        eventData.put("changed_by", staff.getUserId());
        eventData.put("changed_by_name", staff.getName());
        if (via != null) eventData.put("via", via);
        DomainEvent ev = eventService.emit("application", a.getId(), "APPLICATION_STATUS_CHANGED", eventData);

        Student enrolledStudent = null;
        if ("SELECTED".equals(toStatus)) {
            enrolledStudent = studentRepository.findByPersonId(a.getPerson().getId()).orElseGet(() -> {
                int year = resolveBatchStartYear(a.getCycle());
                Student s = new Student();
                s.setPerson(a.getPerson());
                s.setApplication(a);
                s.setMaaId(MaaIdGenerator.forApplicant(year, a.getPerson().getId()));
                s.setAdmissionDate(LocalDate.of(year, 7, 15));
                s.setDepartment(a.getPreferredCourse() != null ? a.getPreferredCourse() : "General");
                s.setEnrollmentStatus("ACTIVE");
                s.setGraduationYear(year + 4);
                s.setVolunteeringDetails("");
                Student saved = studentRepository.save(s);
                eventService.emit("student", saved.getId(), "STUDENT_ENROLLED", Map.of(
                    "person_id", a.getPerson().getId(),
                    "application_id", a.getId(),
                    "maa_id", saved.getMaaId()
                ));
                return saved;
            });
        }

        pendingNotifications.add(new EmailService.StatusUpdateEmail(
            a.getId(),
            a.getApplicationNumber(),
            a.getPerson().getEmail(),
            a.getPerson().getFullName(),
            a.getCycle() != null ? a.getCycle().getCycleName() : null,
            toStatus,
            reason.isEmpty() ? null : reason,
            enrolledStudent != null ? enrolledStudent.getMaaId() : null,
            enrolledStudent != null ? enrolledStudent.getDepartment() : null,
            ev.getEventUuid()
        ));
        return null;
    }

    private Map<String, Object> dispatchStatusEmails(List<EmailService.StatusUpdateEmail> notifications) {
        int sent = 0;
        int failed = 0;
        List<Map<String, Object>> failedItems = new ArrayList<>();
        for (EmailService.StatusUpdateEmail n : notifications) {
            boolean ok = false;
            try {
                ok = emailService.sendApplicationStatusUpdate(n);
            } catch (Exception ignored) {
                ok = false;
            }
            if (ok) {
                sent++;
            } else {
                failed++;
                Map<String, Object> item = new LinkedHashMap<>();
                item.put("application_number", n.applicationNumber());
                item.put("email", n.recipientEmail());
                failedItems.add(item);
            }
        }
        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("emails_sent", sent);
        summary.put("emails_failed", failed);
        summary.put("email_errors", failedItems);
        return summary;
    }

    private void appendEmailResults(Map<String, Object> target, Map<String, Object> emailSummary) {
        if (target != null && emailSummary != null) {
            target.putAll(emailSummary);
        }
    }

    private int resolveBatchStartYear(AdmissionCycle cycle) {
        if (cycle != null && cycle.getAcademicYear() != null && cycle.getAcademicYear().length() >= 4) {
            try {
                return Integer.parseInt(cycle.getAcademicYear().substring(0, 4));
            } catch (NumberFormatException ignored) {}
        }
        return LocalDate.now().getYear();
    }

    private Map<String, Object> toApplicationSummary(Application a) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", a.getId());
        m.put("person_id", a.getPerson().getId());
        m.put("cycle_id", a.getCycle().getId());
        m.put("application_number", a.getApplicationNumber());
        m.put("applicant_name", a.getPerson().getFullName());
        m.put("email", a.getPerson().getEmail());
        m.put("phone", a.getPerson().getPhone());
        m.put("status", a.getStatus());
        m.put("application_data", a.getApplicationData());
        m.put("submitted_at", a.getSubmittedAt() != null ? a.getSubmittedAt().toString() : null);
        m.put("reviewed_by", a.getReviewedBy() != null ? a.getReviewedBy().getId() : null);
        m.put("created_at", a.getCreatedAt() != null ? a.getCreatedAt().toString() : null);
        m.put("updated_at", a.getUpdatedAt() != null ? a.getUpdatedAt().toString() : null);
        return m;
    }
}
