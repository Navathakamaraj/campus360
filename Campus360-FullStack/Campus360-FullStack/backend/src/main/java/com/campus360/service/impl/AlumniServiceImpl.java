package com.campus360.service.impl;

import com.campus360.dto.DomainDtos.*;
import com.campus360.entity.*;
import com.campus360.exception.BusinessRuleException;
import com.campus360.exception.ConflictException;
import com.campus360.exception.ResourceNotFoundException;
import com.campus360.mapper.DomainMapper;
import com.campus360.repository.*;
import com.campus360.security.AuthenticatedPrincipal;
import com.campus360.security.SecurityUtils;
import com.campus360.service.AlumniService;
import com.campus360.service.DomainEventService;
import com.campus360.util.CompanyNormalizer;
import com.campus360.validation.ValidationUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.util.*;

@Service
public class AlumniServiceImpl implements AlumniService {

    private final AlumniRepository alumniRepository;
    private final AlumniRegistrationRepository registrationRepository;
    private final StudentRepository studentRepository;
    private final CareerHistoryRepository careerHistoryRepository;
    private final CompanyRepository companyRepository;
    private final UserRepository userRepository;
    private final CompanyNormalizer companyNormalizer;
    private final DomainEventService eventService;
    private final DomainMapper mapper;

    public AlumniServiceImpl(
        AlumniRepository alumniRepository,
        AlumniRegistrationRepository registrationRepository,
        StudentRepository studentRepository,
        CareerHistoryRepository careerHistoryRepository,
        CompanyRepository companyRepository,
        UserRepository userRepository,
        CompanyNormalizer companyNormalizer,
        DomainEventService eventService,
        DomainMapper mapper
    ) {
        this.alumniRepository = alumniRepository;
        this.registrationRepository = registrationRepository;
        this.studentRepository = studentRepository;
        this.careerHistoryRepository = careerHistoryRepository;
        this.companyRepository = companyRepository;
        this.userRepository = userRepository;
        this.companyNormalizer = companyNormalizer;
        this.eventService = eventService;
        this.mapper = mapper;
    }

    @Override
    @Transactional(readOnly = true)
    public List<Map<String, Object>> listAlumniRegistrations(String registrationStatus) {
        List<AlumniRegistration> list = (registrationStatus != null && !registrationStatus.isBlank())
            ? registrationRepository.findByRegistrationStatusOrderByRegisteredAtDesc(registrationStatus.trim().toUpperCase())
            : registrationRepository.findAllByOrderByRegisteredAtDesc();
        return list.stream().map(r -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", r.getId());
            m.put("person_id", r.getPerson().getId());
            m.put("student_id", r.getStudent().getId());
            m.put("name", r.getPerson().getFullName());
            m.put("application_number", r.getStudent().getApplication() != null ? r.getStudent().getApplication().getApplicationNumber() : null);
            m.put("maa_id", r.getStudent().getMaaId());
            m.put("graduation_year", r.getGraduationYear());
            m.put("department", r.getDepartment());
            m.put("current_company", r.getCurrentCompany());
            m.put("current_job_title", r.getCurrentJobTitle());
            m.put("registration_status", r.getRegistrationStatus());
            m.put("registered_at", r.getRegisteredAt().toString());
            return m;
        }).toList();
    }

    @Override
    @Transactional
    public Map<String, Object> reviewAlumniRegistration(Long id, String rawDecision, String rawReason) {
        AlumniRegistration r = registrationRepository.findById(id)
            .orElseThrow(() -> new ResourceNotFoundException("Registration not found"));
        if (!"PENDING".equals(r.getRegistrationStatus())) {
            throw new ConflictException("Already reviewed");
        }
        String decision = rawDecision == null ? "" : rawDecision.trim().toUpperCase();
        String reason = rawReason == null ? "" : rawReason.trim();
        if ("REJECTED".equals(decision) && reason.isEmpty()) {
            throw new BusinessRuleException("A reason is required when rejecting");
        }
        AuthenticatedPrincipal staff = SecurityUtils.requireStaff();
        User staffUser = staff.getUserId() != null ? userRepository.findById(staff.getUserId()).orElse(null) : null;

        r.setRegistrationStatus(decision);
        r.setReviewReason("REJECTED".equals(decision) ? reason : null);
        r.setVerifiedBy(staffUser);
        r.setVerifiedAt(Instant.now());
        registrationRepository.save(r);

        if ("APPROVED".equals(decision)) {
            Student s = r.getStudent();
            s.setEnrollmentStatus("GRADUATED");
            s.setGraduationYear(r.getGraduationYear());
            studentRepository.save(s);

            Alumni al = alumniRepository.findByStudentId(s.getId()).orElseGet(() -> {
                Alumni created = new Alumni();
                created.setPerson(r.getPerson());
                created.setStudent(s);
                created.setRegistration(r);
                created.setGraduationYear(r.getGraduationYear());
                created.setDepartment(r.getDepartment());
                created.setAlumniStatus("ACTIVE");
                created.setCareerStatus(r.getCurrentCompany() != null && !r.getCurrentCompany().isBlank() ? "EMPLOYED" : "SEEKING_EMPLOYMENT");
                return alumniRepository.save(created);
            });
            if (al.getRegistration() == null) {
                al.setRegistration(r);
                alumniRepository.save(al);
            }
            eventService.emit("alumni", al.getId(), "ALUMNI_APPROVED", Map.of("registration_id", r.getId()));
            if (r.getCurrentCompany() != null && !r.getCurrentCompany().isBlank()) {
                Company company = findOrCreateCompany(r.getCurrentCompany());
                CareerHistory ch = new CareerHistory();
                ch.setAlumni(al);
                ch.setCompany(company);
                ch.setJobTitle(r.getCurrentJobTitle() != null ? r.getCurrentJobTitle() : "Associate");
                ch.setEmploymentType("FULL_TIME");
                ch.setStartDate(LocalDate.now());
                ch.setIsCurrent(true);
                ch.setSource("SELF_REPORTED");
                careerHistoryRepository.save(ch);
                eventService.emit("alumni", al.getId(), "CAREER_ENTRY_ADDED", Map.of(
                    "company_id", company.getId(), "job_title", ch.getJobTitle(), "source", "SELF_REPORTED"
                ));
            }
        } else {
            eventService.emit("alumni_registration", r.getId(), "ALUMNI_REGISTRATION_REJECTED", Map.of("reason", reason));
        }
        return Map.of("id", r.getId(), "registration_status", r.getRegistrationStatus());
    }

    @Override
    @Transactional(readOnly = true)
    public List<Map<String, Object>> listAlumni(String search, String company, Integer graduationYear) {
        String q = search == null ? "" : search.trim().toLowerCase();
        String wantCompany = (company == null || company.isBlank()) ? "" : companyNormalizer.normalize(company);

        List<Map<String, Object>> rows = new ArrayList<>();
        for (Alumni a : alumniRepository.findAllDetailedByOrderByGraduationYearDescIdDesc()) {
            if (graduationYear != null && !graduationYear.equals(a.getGraduationYear())) continue;
            List<CareerHistory> careers = careerHistoryRepository.findByAlumniIdOrderByStartDateDescIdDesc(a.getId());
            CareerHistory cur = careers.stream().filter(c -> Boolean.TRUE.equals(c.getIsCurrent())).findFirst().orElse(null);
            String canonical = cur != null ? cur.getCompany().getNormalizedName() : "";
            if (!wantCompany.isEmpty() && !wantCompany.equals(canonical)) continue;

            String appNo = a.getStudent().getApplication() != null ? a.getStudent().getApplication().getApplicationNumber() : null;
            String name = a.getPerson().getFullName();
            if (!q.isEmpty()) {
                String hay = (name + " " + a.getDepartment() + " " + appNo + " " + a.getStudent().getMaaId()).toLowerCase();
                if (!hay.contains(q)) continue;
            }
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", a.getId());
            m.put("person_id", a.getPerson().getId());
            m.put("student_id", a.getStudent().getId());
            m.put("application_number", appNo);
            m.put("maa_id", a.getStudent().getMaaId());
            m.put("name", name);
            m.put("department", a.getDepartment());
            m.put("graduation_year", a.getGraduationYear());
            m.put("alumni_status", a.getAlumniStatus());
            m.put("current_company", a.getCompanyName() != null ? a.getCompanyName() : (cur != null ? cur.getCompany().getCompanyName() : "-"));
            m.put("canonical_company", canonical);
            m.put("current_title", a.getJobTitle() != null ? a.getJobTitle() : (cur != null ? cur.getJobTitle() : "-"));
            m.put("current_status", a.getCareerStatus() != null ? a.getCareerStatus() : (cur != null ? "EMPLOYED" : "NOT_REPORTED"));
            rows.add(m);
        }
        return rows;
    }

    @Override
    @Transactional(readOnly = true)
    public Map<String, Object> getAlumni(Long id) {
        Alumni a = alumniRepository.findDetailedById(id)
            .orElseThrow(() -> new ResourceNotFoundException("Alumnus not found"));
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", a.getId());
        m.put("person_id", a.getPerson().getId());
        m.put("student_id", a.getStudent().getId());
        m.put("application_number", a.getStudent().getApplication() != null ? a.getStudent().getApplication().getApplicationNumber() : null);
        m.put("maa_id", a.getStudent().getMaaId());
        m.put("graduation_year", a.getGraduationYear());
        m.put("department", a.getDepartment());
        m.put("alumni_status", a.getAlumniStatus());
        m.put("career_status", a.getCareerStatus());
        m.put("company_name", a.getCompanyName());
        m.put("job_title", a.getJobTitle());
        m.put("institution_name", a.getInstitutionName());
        m.put("study_program", a.getStudyProgram());
        m.put("government_department", a.getGovernmentDepartment());
        m.put("other_details", a.getOtherDetails());
        m.put("career_updated_at", a.getCareerUpdatedAt() != null ? a.getCareerUpdatedAt().toString() : null);
        m.put("person", mapper.toPersonMap(a.getPerson()));
        m.put("careers", careerHistoryRepository.findByAlumniIdOrderByStartDateDescIdDesc(a.getId()).stream().map(mapper::toCareerMap).toList());
        m.put("companies", companyRepository.findAll().stream().map(mapper::toCompanyMap).toList());
        return m;
    }

    @Override
    @Transactional(readOnly = true)
    public List<Map<String, Object>> listStudentsForAlumni(String q) {
        String query = q == null ? "" : q.trim().toLowerCase();
        return studentRepository.findAllDetailedByOrderByIdDesc().stream()
            .filter(s -> !alumniRepository.existsByStudentId(s.getId()))
            .map(s -> mapper.toStudentMap(s, 0))
            .filter(m -> query.isEmpty() || (m.get("name") + " " + m.get("application_number") + " " + m.get("maa_id")).toLowerCase().contains(query))
            .limit(20)
            .toList();
    }

    @Override
    @Transactional
    public Map<String, Object> addAlumniFromStudent(AddAlumniRequest req) {
        if (req.student_id() == null) throw new BusinessRuleException("Pick a student from the list");
        Student s = studentRepository.findById(req.student_id())
            .orElseThrow(() -> new ResourceNotFoundException("Pick a student from the list"));
        if (alumniRepository.existsByStudentId(s.getId())) {
            throw new ConflictException("This student is already an alumnus");
        }
        int currentYear = LocalDate.now().getYear();
        if (req.graduation_year() == null || req.graduation_year() < 2000 || req.graduation_year() > currentYear + 1) {
            throw new BusinessRuleException("Enter a valid graduation year");
        }
        boolean hasJob = req.company_name() != null && !req.company_name().isBlank() && req.job_title() != null && !req.job_title().isBlank();
        Alumni al = new Alumni();
        al.setPerson(s.getPerson());
        al.setStudent(s);
        al.setGraduationYear(req.graduation_year());
        al.setDepartment(s.getDepartment());
        al.setAlumniStatus("ACTIVE");
        al.setCareerStatus(hasJob ? "EMPLOYED" : "SEEKING_EMPLOYMENT");
        al.setCompanyName(hasJob ? req.company_name().trim() : null);
        al.setJobTitle(hasJob ? req.job_title().trim() : null);
        al = alumniRepository.save(al);

        s.setEnrollmentStatus("GRADUATED");
        s.setGraduationYear(req.graduation_year());
        studentRepository.save(s);

        eventService.emit("alumni", al.getId(), "ALUMNI_ADDED", Map.of("student_id", s.getId()));
        if (hasJob) {
            Company company = findOrCreateCompany(req.company_name().trim());
            CareerHistory ch = new CareerHistory();
            ch.setAlumni(al);
            ch.setCompany(company);
            ch.setJobTitle(req.job_title().trim());
            ch.setEmploymentType("FULL_TIME");
            ch.setStartDate(LocalDate.now());
            ch.setIsCurrent(true);
            ch.setSource(req.source() != null && !req.source().isBlank() ? req.source() : "SELF_REPORTED");
            careerHistoryRepository.save(ch);
            eventService.emit("alumni", al.getId(), "CAREER_ENTRY_ADDED", Map.of(
                "company_id", company.getId(), "job_title", ch.getJobTitle(), "source", ch.getSource()
            ));
        }
        return Map.of("id", al.getId(), "student_id", s.getId(), "graduation_year", al.getGraduationYear());
    }

    @Override
    @Transactional
    public Map<String, Object> addCareerEntry(Long alumniId, AddCareerRequest req) {
        Alumni al = alumniRepository.findById(alumniId)
            .orElseThrow(() -> new ResourceNotFoundException("Alumnus not found"));
        LocalDate start = ValidationUtils.parseDateOrNull(req.start_date());
        if (req.company_name() == null || req.company_name().isBlank() || req.job_title() == null || req.job_title().isBlank() || start == null) {
            throw new BusinessRuleException("Company, job title and start date are required");
        }
        LocalDate end = ValidationUtils.parseDateOrNull(req.end_date());
        boolean isCurrent = Boolean.TRUE.equals(req.is_current());
        Company company = findOrCreateCompany(req.company_name().trim());
        if (isCurrent) {
            for (CareerHistory cur : careerHistoryRepository.findByAlumniIdAndIsCurrentTrue(alumniId)) {
                cur.setIsCurrent(false);
                if (cur.getEndDate() == null) cur.setEndDate(start);
                careerHistoryRepository.save(cur);
            }
            al.setCareerStatus("EMPLOYED");
            al.setCompanyName(req.company_name().trim());
            al.setJobTitle(req.job_title().trim());
            al.setCareerUpdatedAt(Instant.now());
            alumniRepository.save(al);
        }
        CareerHistory ch = new CareerHistory();
        ch.setAlumni(al);
        ch.setCompany(company);
        ch.setJobTitle(req.job_title().trim());
        ch.setEmploymentType(req.employment_type() != null && !req.employment_type().isBlank() ? req.employment_type() : "FULL_TIME");
        ch.setStartDate(start);
        ch.setEndDate(isCurrent ? null : end);
        ch.setIsCurrent(isCurrent);
        ch.setSource(req.source() != null && !req.source().isBlank() ? req.source() : "SELF_REPORTED");
        ch = careerHistoryRepository.save(ch);
        eventService.emit("alumni", alumniId, "CAREER_ENTRY_ADDED", Map.of(
            "company_id", company.getId(), "job_title", ch.getJobTitle(), "source", ch.getSource()
        ));
        return mapper.toCareerMap(ch);
    }

    @Override
    @Transactional(readOnly = true)
    public List<Map<String, Object>> listCompanies() {
        Map<String, List<Company>> grouped = new LinkedHashMap<>();
        for (Company c : companyRepository.findAll()) {
            grouped.computeIfAbsent(c.getNormalizedName(), k -> new ArrayList<>()).add(c);
        }
        List<Map<String, Object>> result = new ArrayList<>();
        for (Map.Entry<String, List<Company>> entry : grouped.entrySet()) {
            List<Long> ids = entry.getValue().stream().map(Company::getId).toList();
            long alumniCount = careerHistoryRepository.findByCompanyIdIn(ids).stream()
                .filter(ch -> Boolean.TRUE.equals(ch.getIsCurrent()))
                .map(ch -> ch.getAlumni().getId())
                .distinct().count();
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("normalized_name", entry.getKey());
            m.put("variants", entry.getValue().stream().map(mapper::toCompanyMap).toList());
            m.put("alumni_count", alumniCount);
            result.add(m);
        }
        result.sort((a, b) -> Long.compare((Long) b.get("alumni_count"), (Long) a.get("alumni_count")));
        return result;
    }

    @Override
    @Transactional
    public Map<String, Object> mergeCompanies(String normalizedName) {
        List<Company> variants = companyRepository.findByNormalizedNameOrderByIdAsc(normalizedName);
        if (variants.size() < 2) {
            throw new ConflictException("Nothing to merge");
        }
        Company keep = variants.get(0);
        List<Company> drop = variants.subList(1, variants.size());
        List<Long> dropIds = drop.stream().map(Company::getId).toList();
        for (CareerHistory ch : careerHistoryRepository.findByCompanyIdIn(dropIds)) {
            ch.setCompany(keep);
            careerHistoryRepository.save(ch);
        }
        companyRepository.deleteAll(drop);
        eventService.emit("company", keep.getId(), "COMPANIES_MERGED", Map.of("kept", keep.getCompanyName(), "merged_ids", dropIds));
        return Map.of("kept", mapper.toCompanyMap(keep), "merged", drop.size());
    }

    @Override
    public String normalizePreview(String name) {
        return companyNormalizer.normalize(name);
    }

    Company findOrCreateCompany(String rawName) {
        String norm = companyNormalizer.normalize(rawName);
        return companyRepository.findFirstByNormalizedNameOrderByIdAsc(norm).orElseGet(() -> {
            Company c = new Company();
            c.setCompanyName(rawName.trim());
            c.setNormalizedName(norm);
            return companyRepository.save(c);
        });
    }
}
