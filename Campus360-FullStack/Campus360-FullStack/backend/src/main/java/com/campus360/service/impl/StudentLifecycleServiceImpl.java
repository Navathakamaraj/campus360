package com.campus360.service.impl;

import com.campus360.dto.DomainDtos.*;
import com.campus360.dto.PageResponse;
import com.campus360.entity.*;
import com.campus360.exception.BusinessRuleException;
import com.campus360.exception.ResourceNotFoundException;
import com.campus360.mapper.DomainMapper;
import com.campus360.repository.*;
import com.campus360.security.AuthenticatedPrincipal;
import com.campus360.security.SecurityUtils;
import com.campus360.service.DomainEventService;
import com.campus360.service.StudentLifecycleService;
import com.campus360.util.DistrictConstants;
import com.campus360.util.ZoneResolver;
import com.campus360.validation.ValidationUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.util.*;

@Service
public class StudentLifecycleServiceImpl implements StudentLifecycleService {

    private static final Logger log = LoggerFactory.getLogger(StudentLifecycleServiceImpl.class);

    private final StudentRepository studentRepository;
    private final PersonRepository personRepository;
    private final ApplicationRepository applicationRepository;
    private final AlumniRepository alumniRepository;
    private final DocumentRepository documentRepository;
    private final CollegeEventRepository collegeEventRepository;
    private final EventAttendanceRepository attendanceRepository;
    private final VolunteerOpportunityRepository volunteerOpportunityRepository;
    private final VolunteerParticipationRepository volunteerParticipationRepository;
    private final VolunteerActivityRepository volunteerActivityRepository;
    private final CareerHistoryRepository careerHistoryRepository;
    private final UserRepository userRepository;
    private final DomainEventService eventService;
    private final DomainMapper mapper;

    public StudentLifecycleServiceImpl(
        StudentRepository studentRepository,
        PersonRepository personRepository,
        ApplicationRepository applicationRepository,
        AlumniRepository alumniRepository,
        DocumentRepository documentRepository,
        CollegeEventRepository collegeEventRepository,
        EventAttendanceRepository attendanceRepository,
        VolunteerOpportunityRepository volunteerOpportunityRepository,
        VolunteerParticipationRepository volunteerParticipationRepository,
        VolunteerActivityRepository volunteerActivityRepository,
        CareerHistoryRepository careerHistoryRepository,
        UserRepository userRepository,
        DomainEventService eventService,
        DomainMapper mapper
    ) {
        this.studentRepository = studentRepository;
        this.personRepository = personRepository;
        this.applicationRepository = applicationRepository;
        this.alumniRepository = alumniRepository;
        this.documentRepository = documentRepository;
        this.collegeEventRepository = collegeEventRepository;
        this.attendanceRepository = attendanceRepository;
        this.volunteerOpportunityRepository = volunteerOpportunityRepository;
        this.volunteerParticipationRepository = volunteerParticipationRepository;
        this.volunteerActivityRepository = volunteerActivityRepository;
        this.careerHistoryRepository = careerHistoryRepository;
        this.userRepository = userRepository;
        this.eventService = eventService;
        this.mapper = mapper;
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<Map<String, Object>> listStudents(String search, String enrollmentStatus, String department, String zone, int page, int pageSize) {
        int safePage = Math.max(1, page);
        int safeSize = Math.min(200, Math.max(1, pageSize));
        String q = search == null ? "" : search.trim().toLowerCase();

        List<Map<String, Object>> rows = new ArrayList<>();
        for (Student s : studentRepository.findAllDetailedByOrderByIdDesc()) {
            if (enrollmentStatus != null && !enrollmentStatus.isBlank() && !enrollmentStatus.equalsIgnoreCase(s.getEnrollmentStatus())) continue;
            if (department != null && !department.isBlank() && !department.equalsIgnoreCase(s.getDepartment())) continue;
            long attended = attendanceRepository.countByStudentIdAndAttendanceStatus(s.getId(), "PRESENT");
            Map<String, Object> m = mapper.toStudentMap(s, attended);
            if (zone != null && !zone.isBlank() && !zone.equalsIgnoreCase(String.valueOf(m.get("zone")))) continue;
            if (!q.isEmpty()) {
                String haystack = (m.get("name") + " " + m.get("application_number") + " " + m.get("maa_id")).toLowerCase();
                if (!haystack.contains(q)) continue;
            }
            rows.add(m);
        }
        int from = Math.min(rows.size(), (safePage - 1) * safeSize);
        int to = Math.min(rows.size(), from + safeSize);
        return new PageResponse<>(rows.subList(from, to), rows.size(), safePage, safeSize);
    }

    @Override
    @Transactional(readOnly = true)
    public Map<String, Object> lookupStudentByMaaId(String rawMaaId) {
        String id = rawMaaId == null ? "" : rawMaaId.trim().toUpperCase();
        if (!ValidationUtils.isValidMaaId(id)) {
            throw new BusinessRuleException("Enter a Maa ID in the format MAA + batch year + applicant ID");
        }
        Student s = studentRepository.findDetailedByMaaIdIgnoreCase(id)
            .filter(st -> "ACTIVE".equals(st.getEnrollmentStatus()))
            .orElseThrow(() -> new ResourceNotFoundException("No active Maatram student matches this Maa ID"));
        return mapper.toStudentMap(s, attendanceRepository.countByStudentIdAndAttendanceStatus(s.getId(), "PRESENT"));
    }

    @Override
    @Transactional
    public Map<String, Object> graduateStudents(GraduateStudentsRequest req) {
        if (req.ids() == null || req.ids().isEmpty()) {
            throw new BusinessRuleException("Select at least one student");
        }
        int currentYear = LocalDate.now().getYear();
        if (req.graduation_year() == null || req.graduation_year() < 2000 || req.graduation_year() > currentYear + 1) {
            throw new BusinessRuleException("Enter a valid pass-out year");
        }
        AuthenticatedPrincipal staff = SecurityUtils.requireStaff();
        int moved = 0, skipped = 0;
        List<Map<String, Object>> errors = new ArrayList<>();

        for (Long id : req.ids()) {
            Student s = studentRepository.findById(id).orElse(null);
            if (s == null) {
                errors.add(Map.of("id", id, "error", "Student not found"));
                continue;
            }
            if (alumniRepository.existsByStudentId(s.getId())) {
                skipped++;
                continue;
            }
            if (!"ACTIVE".equals(s.getEnrollmentStatus())) {
                Map<String, Object> err = new LinkedHashMap<>();
                err.put("id", id);
                err.put("application_number", s.getApplication() != null ? s.getApplication().getApplicationNumber() : null);
                err.put("maa_id", s.getMaaId());
                err.put("error", "Student is " + s.getEnrollmentStatus().toLowerCase());
                errors.add(err);
                continue;
            }
            graduateSingle(s, req.graduation_year(), staff.getUserId(), "pass_out");
            moved++;
        }
        return Map.of("moved", moved, "skipped", skipped, "errors", errors);
    }

    @Scheduled(cron = "${app.batch-completion.cron:0 0 2 * * *}")
    @Transactional
    @Override
    public int runScheduledBatchCompletion() {
        int currentYear = LocalDate.now().getYear();
        List<Student> due = studentRepository.findByEnrollmentStatusAndGraduationYearLessThanEqual("ACTIVE", currentYear);
        int count = 0;
        for (Student s : due) {
            if (!alumniRepository.existsByStudentId(s.getId())) {
                graduateSingle(s, s.getGraduationYear(), null, "batch_completion");
                count++;
            }
        }
        if (count > 0) {
            log.info("Scheduled batch completion transitioned {} student(s) to alumni", count);
        }
        return count;
    }

    private void graduateSingle(Student s, int graduationYear, Long changedBy, String via) {
        s.setEnrollmentStatus("GRADUATED");
        s.setGraduationYear(graduationYear);
        studentRepository.save(s);
        Map<String, Object> gradData = new LinkedHashMap<>();
        gradData.put("graduation_year", graduationYear);
        gradData.put("via", via);
        if (changedBy != null) gradData.put("changed_by", changedBy);
        eventService.emit("student", s.getId(), "STUDENT_GRADUATED", gradData);

        Alumni al = new Alumni();
        al.setPerson(s.getPerson());
        al.setStudent(s);
        al.setGraduationYear(graduationYear);
        al.setDepartment(s.getDepartment());
        al.setAlumniStatus("ACTIVE");
        al.setCareerStatus("SEEKING_EMPLOYMENT");
        al = alumniRepository.save(al);
        eventService.emit("alumni", al.getId(), "ALUMNI_ADDED", Map.of(
            "student_id", s.getId(), "graduation_year", graduationYear, "via", via
        ));
    }

    @Override
    @Transactional(readOnly = true)
    public List<Map<String, Object>> searchPersons(String q) {
        return personRepository.search(q).stream().limit(25).map(p -> {
            Map<String, Object> m = mapper.toPersonMap(p);
            m.put("stage", stageOf(p.getId()));
            return m;
        }).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public Map<String, Object> getPersonTimeline(Long personId) {
        Person p = personRepository.findById(personId)
            .orElseThrow(() -> new ResourceNotFoundException("Person not found"));
        Student st = studentRepository.findByPersonId(personId).orElse(null);
        Alumni al = alumniRepository.findByPersonId(personId).orElse(null);

        List<Map<String, Object>> apps = applicationRepository.findByPersonIdOrderByIdDesc(personId).stream().map(a -> {
            Map<String, Object> am = new LinkedHashMap<>();
            am.put("id", a.getId());
            am.put("application_number", a.getApplicationNumber());
            am.put("cycle_name", a.getCycle().getCycleName());
            am.put("status", a.getStatus());
            am.put("submitted_at", a.getSubmittedAt() != null ? a.getSubmittedAt().toString() : null);
            return am;
        }).toList();

        List<Map<String, Object>> attendance = st == null ? List.of() : attendanceRepository.findByStudentIdOrderByMarkedAtDesc(st.getId()).stream().map(ea -> {
            Map<String, Object> am = new LinkedHashMap<>();
            am.put("id", ea.getId());
            am.put("event_id", ea.getEvent().getId());
            am.put("event_name", ea.getEvent().getEventName());
            am.put("attendance_status", ea.getAttendanceStatus());
            am.put("marked_at", ea.getMarkedAt().toString());
            return am;
        }).toList();

        Map<String, Object> res = new LinkedHashMap<>();
        res.put("person", mapper.toPersonMap(p));
        res.put("stage", stageOf(personId));
        res.put("applications", apps);
        res.put("student", st != null ? mapper.toStudentMap(st, 0) : null);
        res.put("attendance", attendance);
        res.put("alumni", al != null ? Map.of("id", al.getId(), "graduation_year", al.getGraduationYear(), "alumni_status", al.getAlumniStatus()) : null);
        res.put("careers", al != null ? careerHistoryRepository.findByAlumniIdOrderByStartDateDescIdDesc(al.getId()).stream().map(mapper::toCareerMap).toList() : List.of());
        res.put("documents", documentRepository.findByPersonIdOrderByIdDesc(personId).stream().map(mapper::toDocumentMap).toList());
        res.put("events", eventService.eventsForPerson(personId).stream().map(mapper::toDomainEventMap).toList());
        return res;
    }

    @Override
    @Transactional(readOnly = true)
    public List<Map<String, Object>> listCollegeEvents() {
        return collegeEventRepository.findAllByOrderByEventDateDescIdDesc().stream().map(ev -> {
            List<EventAttendance> rows = attendanceRepository.findByEventId(ev.getId());
            long present = rows.stream().filter(r -> "PRESENT".equals(r.getAttendanceStatus())).count();
            return mapper.toCollegeEventMap(ev, rows.size(), present);
        }).toList();
    }

    @Override
    @Transactional
    public Map<String, Object> createCollegeEvent(CreateCollegeEventRequest req) {
        CollegeEvent ev = new CollegeEvent();
        ev.setEventName(req.event_name().trim());
        ev.setEventDate(req.event_date());
        ev.setLocation(req.location() != null ? req.location().trim() : null);
        ev.setDescription(req.description() != null ? req.description().trim() : null);
        ev = collegeEventRepository.save(ev);
        eventService.emit("college_event", ev.getId(), "EVENT_CREATED", Map.of("event_name", ev.getEventName()));
        return mapper.toCollegeEventMap(ev, 0, 0);
    }

    @Override
    @Transactional(readOnly = true)
    public Map<String, Object> getAttendance(Long eventId) {
        CollegeEvent ev = collegeEventRepository.findById(eventId)
            .orElseThrow(() -> new ResourceNotFoundException("Event not found"));
        Map<Long, EventAttendance> byStudent = new HashMap<>();
        attendanceRepository.findByEventId(eventId).forEach(ea -> byStudent.put(ea.getStudent().getId(), ea));

        List<Map<String, Object>> rows = studentRepository.findByEnrollmentStatusOrderByIdDesc("ACTIVE").stream().map(s -> {
            EventAttendance ea = byStudent.get(s.getId());
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("student_id", s.getId());
            m.put("application_number", s.getApplication() != null ? s.getApplication().getApplicationNumber() : null);
            m.put("maa_id", s.getMaaId());
            m.put("name", s.getPerson().getFullName());
            m.put("department", s.getDepartment());
            m.put("attendance_status", ea != null ? ea.getAttendanceStatus() : null);
            return m;
        }).toList();

        return Map.of("event", mapper.toCollegeEventMap(ev, byStudent.size(), 0), "rows", rows);
    }

    @Override
    @Transactional
    public Map<String, Object> markAttendance(Long eventId, List<AttendanceMarkItem> marks) {
        CollegeEvent ev = collegeEventRepository.findById(eventId)
            .orElseThrow(() -> new ResourceNotFoundException("Event not found"));
        if (marks == null) throw new BusinessRuleException("Attendance marks must be a list");

        AuthenticatedPrincipal staff = SecurityUtils.requireStaff();
        User staffUser = staff.getUserId() != null ? userRepository.findById(staff.getUserId()).orElse(null) : null;
        int changed = 0;

        for (AttendanceMarkItem item : marks) {
            if (item == null || !List.of("PRESENT", "ABSENT", "EXCUSED").contains(item.attendance_status())) {
                throw new BusinessRuleException("Each attendance mark must include an active student's Maa ID and a valid status");
            }
            Student s = studentRepository.findDetailedByMaaIdIgnoreCase(item.maa_id())
                .filter(st -> "ACTIVE".equals(st.getEnrollmentStatus()))
                .orElseThrow(() -> new BusinessRuleException("Invalid or inactive student Maa ID: " + item.maa_id()));

            EventAttendance ea = attendanceRepository.findByEventIdAndStudentId(eventId, s.getId()).orElse(null);
            if (ea != null && item.attendance_status().equals(ea.getAttendanceStatus())) continue;
            if (ea == null) {
                ea = new EventAttendance();
                ea.setEvent(ev);
                ea.setStudent(s);
            }
            ea.setAttendanceStatus(item.attendance_status());
            ea.setMarkMethod("MANUAL");
            ea.setMarkedBy(staffUser);
            ea.setMarkedAt(Instant.now());
            attendanceRepository.save(ea);
            changed++;
        }
        if (changed > 0) {
            eventService.emit("college_event", eventId, "ATTENDANCE_MARKED", Map.of("count", changed));
        }
        return Map.of("changed", changed);
    }

    @Override
    @Transactional
    public Map<String, Object> markAttendanceByMaaId(Long eventId, String rawMaaId) {
        CollegeEvent ev = collegeEventRepository.findById(eventId)
            .orElseThrow(() -> new ResourceNotFoundException("Event not found"));
        String id = rawMaaId == null ? "" : rawMaaId.trim().toUpperCase();
        if (!ValidationUtils.isValidMaaId(id)) {
            throw new BusinessRuleException("Enter a Maa ID in the format MAA + batch year + applicant ID");
        }
        Student s = studentRepository.findDetailedByMaaIdIgnoreCase(id)
            .filter(st -> "ACTIVE".equals(st.getEnrollmentStatus()))
            .orElseThrow(() -> new ResourceNotFoundException("No active Maatram student matches this Maa ID"));

        EventAttendance ea = attendanceRepository.findByEventIdAndStudentId(eventId, s.getId()).orElse(null);
        if (ea != null && "PRESENT".equals(ea.getAttendanceStatus())) {
            return Map.of("already_present", true, "student", mapper.toStudentMap(s, 0));
        }
        AuthenticatedPrincipal staff = SecurityUtils.requireStaff();
        User staffUser = staff.getUserId() != null ? userRepository.findById(staff.getUserId()).orElse(null) : null;
        if (ea == null) {
            ea = new EventAttendance();
            ea.setEvent(ev);
            ea.setStudent(s);
        }
        ea.setAttendanceStatus("PRESENT");
        ea.setMarkMethod("QR");
        ea.setMarkedBy(staffUser);
        ea.setMarkedAt(Instant.now());
        attendanceRepository.save(ea);
        eventService.emit("college_event", eventId, "ATTENDANCE_MARKED_BY_QR", Map.of("student_id", s.getId(), "maa_id", s.getMaaId()));
        return Map.of("already_present", false, "student", mapper.toStudentMap(s, 0));
    }

    @Override
    @Transactional
    public Map<String, Object> getVolunteeringAdmin() {
        LocalDate today = LocalDate.now();
        List<Map<String, Object>> opportunities = volunteerOpportunityRepository.findAllByOrderByCreatedAtDesc().stream().map(opp -> {
            List<VolunteerParticipation> participants = volunteerParticipationRepository.findByOpportunityId(opp.getId());
            if ((participants.size() >= opp.getVolunteersNeeded() || opp.getEventDate().isBefore(today)) && "OPEN".equals(opp.getStatus())) {
                opp.setStatus("CLOSED");
                volunteerOpportunityRepository.save(opp);
            }
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", opp.getId());
            m.put("title", opp.getTitle());
            m.put("description", opp.getDescription());
            m.put("event_date", opp.getEventDate().toString());
            m.put("location", opp.getLocation());
            m.put("volunteers_needed", opp.getVolunteersNeeded());
            m.put("participants_needed", opp.getVolunteersNeeded());
            m.put("eligible_department", opp.getEligibleDepartment() != null ? opp.getEligibleDepartment() : "");
            m.put("status", opp.getStatus());
            m.put("registered", participants.size());
            m.put("created_at", opp.getCreatedAt() != null ? opp.getCreatedAt().toString() : null);
            m.put("participants", participants.stream().map(vp -> {
                Student s = vp.getStudent();
                Map<String, Object> pm = new LinkedHashMap<>();
                pm.put("id", vp.getId());
                pm.put("student_id", s.getId());
                pm.put("student_name", s.getPerson().getFullName());
                pm.put("application_number", s.getApplication() != null ? s.getApplication().getApplicationNumber() : null);
                pm.put("maa_id", s.getMaaId());
                pm.put("department", s.getDepartment());
                pm.put("status", vp.getStatus());
                return pm;
            }).toList());
            return m;
        }).toList();

        List<Map<String, Object>> activities = volunteerActivityRepository.findAllByOrderByEventDateDescIdDesc().stream().map(act -> {
            Student s = act.getStudent();
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", act.getId());
            m.put("student_id", s.getId());
            m.put("student_name", s.getPerson().getFullName());
            m.put("application_number", s.getApplication() != null ? s.getApplication().getApplicationNumber() : null);
            m.put("maa_id", s.getMaaId());
            m.put("department", s.getDepartment());
            m.put("enrollment_status", s.getEnrollmentStatus());
            m.put("activity_name", act.getActivityName());
            m.put("event_date", act.getEventDate().toString());
            m.put("details", act.getDetails());
            m.put("document", act.getDocument() != null ? mapper.toDocumentMap(act.getDocument()) : act.getDocumentMetadata());
            m.put("review_status", act.getReviewStatus());
            m.put("review_reason", act.getReviewReason());
            return m;
        }).toList();

        List<Map<String, Object>> ranking = studentRepository.findByEnrollmentStatusOrderByIdDesc("ACTIVE").stream().map(s -> {
            long verified = volunteerActivityRepository.countByStudentIdAndReviewStatus(s.getId(), "VERIFIED");
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("student_id", s.getId());
            m.put("student_name", s.getPerson().getFullName());
            m.put("application_number", s.getApplication() != null ? s.getApplication().getApplicationNumber() : null);
            m.put("maa_id", s.getMaaId());
            m.put("department", s.getDepartment());
            m.put("verified_activities", verified);
            return m;
        }).sorted((a, b) -> {
            int cmp = Long.compare((Long) b.get("verified_activities"), (Long) a.get("verified_activities"));
            if (cmp != 0) return cmp;
            return String.valueOf(a.get("student_name")).compareToIgnoreCase(String.valueOf(b.get("student_name")));
        }).toList();

        return Map.of("opportunities", opportunities, "activities", activities, "ranking", ranking);
    }

    @Override
    @Transactional
    public Map<String, Object> createVolunteerOpportunity(CreateVolunteerOpportunityRequest req) {
        LocalDate date = ValidationUtils.parseDateOrNull(req.event_date());
        if (!ValidationUtils.isValidText(req.title(), 3, 100)
            || !ValidationUtils.isValidText(req.description(), 2, 500)
            || !ValidationUtils.isValidText(req.location(), 2, 100)
            || date == null || date.isBefore(LocalDate.now())
            || req.volunteers_needed() == null || req.volunteers_needed() < 1 || req.volunteers_needed() > 10000) {
            throw new BusinessRuleException("Enter a valid title, description, date, location and volunteer limit");
        }
        String dept = req.eligible_department() == null ? "" : req.eligible_department().trim();
        if (!dept.isEmpty()) {
            Set<String> validDepts = new HashSet<>(DistrictConstants.COURSE_DEPARTMENTS);
            validDepts.addAll(studentRepository.findDistinctDepartments());
            if (!validDepts.contains(dept)) {
                throw new BusinessRuleException("Choose a valid eligible department");
            }
        }
        VolunteerOpportunity opp = new VolunteerOpportunity();
        opp.setTitle(req.title().trim());
        opp.setDescription(req.description().trim());
        opp.setEventDate(date);
        opp.setLocation(req.location().trim());
        opp.setVolunteersNeeded(req.volunteers_needed());
        opp.setEligibleDepartment(dept.isEmpty() ? null : dept);
        opp.setStatus("OPEN");
        opp = volunteerOpportunityRepository.save(opp);
        eventService.emit("volunteer_opportunity", opp.getId(), "VOLUNTEER_REQUEST_POSTED", Map.of(
            "title", opp.getTitle(), "volunteers_needed", opp.getVolunteersNeeded()
        ));
        return Map.of(
            "id", opp.getId(), "title", opp.getTitle(), "description", opp.getDescription(),
            "event_date", opp.getEventDate().toString(), "location", opp.getLocation(),
            "volunteers_needed", opp.getVolunteersNeeded(), "eligible_department", dept,
            "status", opp.getStatus()
        );
    }

    @Override
    @Transactional
    public Map<String, Object> reviewVolunteerActivity(Long activityId, String rawDecision, String rawReason) {
        VolunteerActivity act = volunteerActivityRepository.findById(activityId)
            .orElseThrow(() -> new ResourceNotFoundException("Volunteering activity not found"));
        String decision = rawDecision == null ? "" : rawDecision.trim().toUpperCase();
        if (!List.of("VERIFIED", "REJECTED").contains(decision)) {
            throw new BusinessRuleException("Choose a valid review decision");
        }
        String reason = rawReason == null ? "" : rawReason.trim();
        if ("REJECTED".equals(decision) && !ValidationUtils.isValidText(reason, 1, 300)) {
            throw new BusinessRuleException("Enter a valid reason of up to 300 characters");
        }
        AuthenticatedPrincipal staff = SecurityUtils.requireStaff();
        User staffUser = staff.getUserId() != null ? userRepository.findById(staff.getUserId()).orElse(null) : null;
        act.setReviewStatus(decision);
        act.setReviewReason("REJECTED".equals(decision) ? reason : null);
        act.setReviewedAt(Instant.now());
        act.setReviewedBy(staffUser);
        act = volunteerActivityRepository.save(act);

        Map<String, Object> ev = new LinkedHashMap<>();
        ev.put("activity_id", act.getId());
        ev.put("decision", decision);
        ev.put("reason", act.getReviewReason());
        eventService.emit("student", act.getStudent().getId(), "VOLUNTEER_ACTIVITY_REVIEWED", ev);
        return Map.of("id", act.getId(), "review_status", act.getReviewStatus(), "review_reason", act.getReviewReason() != null ? act.getReviewReason() : "");
    }

    private String stageOf(Long personId) {
        if (alumniRepository.findByPersonId(personId).isPresent()) return "ALUMNUS";
        if (studentRepository.findByPersonId(personId).isPresent()) return "STUDENT";
        if (!applicationRepository.findByPersonIdOrderByIdDesc(personId).isEmpty()) return "APPLICANT";
        boolean isStaff = userRepository.findAll().stream().anyMatch(u -> u.getPerson() != null && personId.equals(u.getPerson().getId()));
        if (isStaff) return "STAFF";
        return "PERSON";
    }
}
