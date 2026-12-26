package com.campus360.service.impl;

import com.campus360.entity.*;
import com.campus360.exception.BusinessRuleException;
import com.campus360.exception.ConflictException;
import com.campus360.exception.ForbiddenException;
import com.campus360.exception.ResourceNotFoundException;
import com.campus360.mapper.DomainMapper;
import com.campus360.repository.*;
import com.campus360.service.DomainEventService;
import com.campus360.service.EmailService;
import com.campus360.service.PortalService;
import com.campus360.util.CompanyNormalizer;
import com.campus360.util.DistrictConstants;
import com.campus360.util.MaaIdGenerator;
import com.campus360.validation.ValidationUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.util.*;

@Service
public class PortalServiceImpl implements PortalService {

    private final PersonRepository personRepository;
    private final AdmissionCycleRepository cycleRepository;
    private final ApplicationRepository applicationRepository;
    private final DocumentRepository documentRepository;
    private final StudentRepository studentRepository;
    private final AlumniRepository alumniRepository;
    private final CareerHistoryRepository careerHistoryRepository;
    private final CompanyRepository companyRepository;
    private final VolunteerOpportunityRepository volunteerOpportunityRepository;
    private final VolunteerParticipationRepository volunteerParticipationRepository;
    private final VolunteerActivityRepository volunteerActivityRepository;
    private final DomainEventRepository domainEventRepository;
    private final DomainEventService eventService;
    private final EmailService emailService;
    private final CompanyNormalizer companyNormalizer;
    private final DomainMapper mapper;

    public PortalServiceImpl(
        PersonRepository personRepository,
        AdmissionCycleRepository cycleRepository,
        ApplicationRepository applicationRepository,
        DocumentRepository documentRepository,
        StudentRepository studentRepository,
        AlumniRepository alumniRepository,
        CareerHistoryRepository careerHistoryRepository,
        CompanyRepository companyRepository,
        VolunteerOpportunityRepository volunteerOpportunityRepository,
        VolunteerParticipationRepository volunteerParticipationRepository,
        VolunteerActivityRepository volunteerActivityRepository,
        DomainEventRepository domainEventRepository,
        DomainEventService eventService,
        EmailService emailService,
        CompanyNormalizer companyNormalizer,
        DomainMapper mapper
    ) {
        this.personRepository = personRepository;
        this.cycleRepository = cycleRepository;
        this.applicationRepository = applicationRepository;
        this.documentRepository = documentRepository;
        this.studentRepository = studentRepository;
        this.alumniRepository = alumniRepository;
        this.careerHistoryRepository = careerHistoryRepository;
        this.companyRepository = companyRepository;
        this.volunteerOpportunityRepository = volunteerOpportunityRepository;
        this.volunteerParticipationRepository = volunteerParticipationRepository;
        this.volunteerActivityRepository = volunteerActivityRepository;
        this.domainEventRepository = domainEventRepository;
        this.eventService = eventService;
        this.emailService = emailService;
        this.companyNormalizer = companyNormalizer;
        this.mapper = mapper;
    }

    @Override
    @Transactional(readOnly = true)
    public Map<String, Object> applicantLookup(String rawEmail) {
        String email = ValidationUtils.normalizeEmail(rawEmail);
        if (!ValidationUtils.isValidEmail(email)) throw new BusinessRuleException("Enter a valid email address");
        AdmissionCycle open = cycleRepository.findFirstByStatusOrderByIdDesc("OPEN").orElse(null);
        Person p = personRepository.findByEmailIgnoreCase(email).orElse(null);

        List<Map<String, Object>> apps = new ArrayList<>();
        if (p != null) {
            for (Application a : applicationRepository.findByPersonIdOrderByIdDesc(p.getId())) {
                if ("DRAFT".equals(a.getStatus())) continue;
                List<Map<String, Object>> docs = documentRepository.findByApplicationIdOrderByIdAsc(a.getId()).stream().map(d -> {
                    Map<String, Object> dm = new LinkedHashMap<>();
                    dm.put("id", d.getId());
                    dm.put("label", d.getLabel() != null ? d.getLabel() : d.getDocType());
                    dm.put("file_name", d.getFileName());
                    dm.put("content_type", d.getContentType());
                    dm.put("upload_status", d.getUploadStatus());
                    dm.put("review_status", d.getReviewStatus());
                    dm.put("review_reason", d.getReviewReason());
                    return dm;
                }).toList();

                List<Map<String, Object>> steps = domainEventRepository
                    .findByAggregateTypeAndAggregateIdAndEventTypeInOrderByIdAsc(
                        "application", a.getId(), List.of("APPLICATION_SUBMITTED", "APPLICATION_STATUS_CHANGED"))
                    .stream().map(ev -> {
                        Map<String, Object> sm = new LinkedHashMap<>();
                        sm.put("at", ev.getOccurredAt().toString());
                        sm.put("status", "APPLICATION_SUBMITTED".equals(ev.getEventType()) ? "SUBMITTED" : ev.getEventData().get("to"));
                        sm.put("reason", ev.getEventData().get("reason"));
                        return sm;
                    }).toList();

                Map<String, Object> am = new LinkedHashMap<>();
                am.put("id", a.getId());
                am.put("application_number", a.getApplicationNumber());
                am.put("status", a.getStatus());
                am.put("submitted_at", a.getSubmittedAt() != null ? a.getSubmittedAt().toString() : null);
                am.put("cycle_name", a.getCycle().getCycleName());
                am.put("cycle_id", a.getCycle().getId());
                am.put("documents", docs);
                am.put("steps", steps);
                apps.add(am);
            }
        }

        Student st = p != null ? studentRepository.findByPersonId(p.getId()).orElse(null) : null;
        Alumni al = st != null ? alumniRepository.findByStudentId(st.getId()).orElse(null) : null;
        Map<String, Object> alumniMap = null;
        if (al != null) {
            List<Map<String, Object>> careers = careerHistoryRepository.findByAlumniIdOrderByStartDateDescIdDesc(al.getId()).stream().map(mapper::toCareerMap).toList();
            alumniMap = new LinkedHashMap<>();
            alumniMap.put("id", al.getId());
            alumniMap.put("graduation_year", al.getGraduationYear());
            alumniMap.put("department", al.getDepartment());
            alumniMap.put("alumni_status", al.getAlumniStatus());
            alumniMap.put("career_status", al.getCareerStatus() != null ? al.getCareerStatus() : "SEEKING_EMPLOYMENT");
            alumniMap.put("company_name", al.getCompanyName() != null ? al.getCompanyName() : "");
            alumniMap.put("job_title", al.getJobTitle() != null ? al.getJobTitle() : "");
            alumniMap.put("institution_name", al.getInstitutionName() != null ? al.getInstitutionName() : "");
            alumniMap.put("study_program", al.getStudyProgram() != null ? al.getStudyProgram() : "");
            alumniMap.put("government_department", al.getGovernmentDepartment() != null ? al.getGovernmentDepartment() : "");
            alumniMap.put("other_details", al.getOtherDetails() != null ? al.getOtherDetails() : "");
            alumniMap.put("career_updated_at", al.getCareerUpdatedAt() != null ? al.getCareerUpdatedAt().toString() : null);
            alumniMap.put("careers", careers);
        }

        boolean canApply = open != null && (p == null || !applicationRepository.existsByPersonIdAndCycleIdAndStatusNot(p.getId(), open.getId(), "DRAFT"));
        Map<String, Object> res = new LinkedHashMap<>();
        res.put("email", email);
        res.put("person", p != null ? Map.of(
            "first_name", p.getFirstName(),
            "last_name", p.getLastName(),
            "phone", p.getPhone() != null ? p.getPhone() : "",
            "profile_photo_data", p.getProfilePhotoData() != null ? p.getProfilePhotoData() : ""
        ) : null);
        res.put("openCycle", open != null ? mapper.toCycleMap(open) : null);
        res.put("student", st != null ? mapper.toStudentMap(st, 0) : null);
        res.put("alumni", alumniMap);
        res.put("applications", apps);
        res.put("canApply", canApply);
        return res;
    }

    @Override
    @Transactional
    @SuppressWarnings("unchecked")
    public Map<String, Object> submitApplication(String rawEmail, Map<String, Object> f) {
        String email = ValidationUtils.normalizeEmail(rawEmail);
        AdmissionCycle open = cycleRepository.findFirstByStatusOrderByIdDesc("OPEN")
            .orElseThrow(() -> new ConflictException("Applications are closed right now"));
        if (LocalDate.now().isAfter(open.getEndDate())) {
            throw new ConflictException("The " + open.getCycleName() + " cycle closed on " + open.getEndDate());
        }

        List<String> errs = new ArrayList<>();
        String firstName = str(f.get("first_name"));
        String lastName = str(f.get("last_name"));
        String phone = str(f.get("phone"));
        String gender = str(f.get("gender"));
        String district = str(f.get("district"));
        String school10 = str(f.get("school_10"));
        String school12 = str(f.get("school_12"));
        String course = str(f.get("preferred_course"));
        String fatherName = str(f.get("father_name"));
        String fatherJob = str(f.get("father_job"));
        String motherName = str(f.get("mother_name"));
        String motherJob = str(f.get("mother_job"));
        String referralSource = str(f.get("referral_source"));
        String referralName = str(f.get("referral_name"));
        String referralPhone = str(f.get("referral_phone"));
        String referralOther = str(f.get("referral_other"));
        LocalDate dob = ValidationUtils.parseDateOrNull(str(f.get("date_of_birth")));

        if (!ValidationUtils.isValidText(firstName, 1, 80)) errs.add("first name");
        if (!ValidationUtils.isValidText(lastName, 1, 80)) errs.add("last name");
        if (!ValidationUtils.isValidPhone(phone)) errs.add("10-digit phone");
        if (dob == null || dob.isAfter(LocalDate.now())) errs.add("valid date of birth");
        if (!List.of("Female", "Male", "Other").contains(gender)) errs.add("gender");
        if (!DistrictConstants.DISTRICTS.contains(district)) errs.add("district");
        if (!ValidationUtils.isValidText(school10, 2, 150)) errs.add("10th school");
        if (!ValidationUtils.isValidText(school12, 2, 150)) errs.add("12th school");
        if (!DistrictConstants.COURSE_DEPARTMENTS.contains(course)) errs.add("preferred course");
        if (!ValidationUtils.isValidText(fatherName, 2, 80)) errs.add("father name");
        if (!ValidationUtils.isValidText(fatherJob, 2, 100)) errs.add("father occupation");
        if (!ValidationUtils.isValidText(motherName, 2, 80)) errs.add("mother name");
        if (!ValidationUtils.isValidText(motherJob, 2, 100)) errs.add("mother occupation");
        if (!DistrictConstants.REFERRAL_SOURCES.contains(referralSource)) errs.add("referral source");
        if ("Other".equals(referralSource) && !ValidationUtils.isValidText(referralOther, 2, 100)) errs.add("other referral source");
        if (!ValidationUtils.isValidText(referralName, 2, 100)) errs.add("referral name");
        if (!ValidationUtils.isValidPhone(referralPhone)) errs.add("10-digit referral phone");

        Double marks10 = parseDouble(f.get("marks_10"));
        Double marks12 = parseDouble(f.get("marks_12"));
        Double income = parseDouble(f.get("family_income"));
        if (marks10 == null || marks10 < 0 || marks10 > 100) errs.add("10th marks between 0 and 100");
        if (marks12 == null || marks12 < 0 || marks12 > 100) errs.add("12th marks between 0 and 100");
        if (income == null || income < 0 || income > 1_000_000_000d) errs.add("family income");

        List<Map<String, Object>> siblings = f.get("siblings") instanceof List<?> list
            ? (List<Map<String, Object>>) list : List.of();
        List<Map<String, Object>> docs = f.get("documents") instanceof List<?> list
            ? (List<Map<String, Object>>) list : List.of();
        if (docs.size() != ValidationUtils.REQUIRED_APPLICATION_DOC_TYPES.size()) {
            errs.add("all required documents");
        }
        if (!errs.isEmpty()) {
            throw new BusinessRuleException("Please check: " + String.join(", ", errs));
        }

        Person existing = personRepository.findByEmailIgnoreCase(email).orElse(null);
        if (existing != null && applicationRepository.existsByPersonIdAndCycleIdAndStatusNot(existing.getId(), open.getId(), "DRAFT")) {
            throw new ConflictException("You have already applied in this cycle");
        }

        List<String> riskFlags = new ArrayList<>();
        if (personRepository.existsByPhoneAndEmailNotIgnoreCase(phone, email)) {
            riskFlags.add("Mobile number is already linked to another account");
        }
        if (!personRepository.findPotentialDuplicates(firstName.trim(), lastName.trim(), dob, email).isEmpty()) {
            riskFlags.add("Name and date of birth match another applicant");
        }

        Person person = existing != null ? existing : new Person();
        boolean isNewPerson = existing == null;
        person.setFirstName(firstName.trim());
        person.setLastName(lastName.trim());
        person.setEmail(email);
        person.setPhone(phone.trim());
        person.setDateOfBirth(dob);
        person.setGender(gender);
        person = personRepository.save(person);
        if (isNewPerson) {
            eventService.emit("person", person.getId(), "PERSON_CREATED", Map.of("name", person.getFullName()));
        }

        Map<String, Object> appData = new LinkedHashMap<>();
        appData.put("district", district);
        appData.put("school", school12.trim());
        appData.put("school_10", school10.trim());
        appData.put("school_12", school12.trim());
        appData.put("marks_10", marks10);
        appData.put("marks_12", marks12);
        appData.put("hsc_marks", marks12);
        appData.put("family_income", income);
        appData.put("preferred_course", course);
        appData.put("father_name", fatherName.trim());
        appData.put("father_job", fatherJob.trim());
        appData.put("mother_name", motherName.trim());
        appData.put("mother_job", motherJob.trim());
        appData.put("siblings_count", siblings.size());
        appData.put("siblings", siblings);
        appData.put("referral_source", referralSource);
        appData.put("referral_name", referralName.trim());
        appData.put("referral_phone", referralPhone.trim());
        appData.put("referral_other", "Other".equals(referralSource) ? referralOther.trim() : null);
        appData.put("documents", docs);
        appData.put("risk_flags", riskFlags);

        Application app = new Application();
        app.setPerson(person);
        app.setCycle(open);
        app.setApplicationNumber("TEMP-" + UUID.randomUUID().toString().substring(0, 8));
        app.setStatus("SUBMITTED");
        app.setDistrict(district);
        app.setPreferredCourse(course);
        app.setApplicationData(appData);
        app.setSubmittedAt(Instant.now());
        app = applicationRepository.save(app);

        app.setApplicationNumber(MaaIdGenerator.applicationNumber(open.getAcademicYear(), app.getId()));
        app = applicationRepository.save(app);

        eventService.emit("application", app.getId(), "APPLICATION_SUBMITTED", Map.of("application_number", app.getApplicationNumber()));
        if (!riskFlags.isEmpty()) {
            eventService.emit("application", app.getId(), "APPLICATION_FLAGGED_FOR_REVIEW", Map.of("flags", riskFlags));
        }

        // Send real confirmation email idempotently (errors are logged without failing the submitted application)
        emailService.sendApplicationConfirmation(app);

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("id", app.getId());
        out.put("application_number", app.getApplicationNumber());
        out.put("status", app.getStatus());
        return out;
    }

    @Override
    @Transactional
    public Map<String, Object> updateStudentProfile(String rawEmail, Map<String, Object> profile) {
        String email = ValidationUtils.normalizeEmail(rawEmail);
        Person p = personRepository.findByEmailIgnoreCase(email)
            .orElseThrow(() -> new ResourceNotFoundException("Student record not found"));
        Student s = studentRepository.findByPersonId(p.getId())
            .orElseThrow(() -> new ResourceNotFoundException("Student record not found"));
        String first = str(profile.get("first_name"));
        String last = str(profile.get("last_name"));
        String phone = str(profile.get("phone"));
        if (!ValidationUtils.isValidText(first, 1, 80) || !ValidationUtils.isValidText(last, 1, 80)) {
            throw new BusinessRuleException("First and last names are required (up to 80 characters)");
        }
        if (!ValidationUtils.isValidPhone(phone)) {
            throw new BusinessRuleException("Enter a 10-digit mobile number");
        }
        p.setFirstName(first.trim());
        p.setLastName(last.trim());
        p.setPhone(phone.trim());
        if (profile.containsKey("profile_photo_data")) {
            Object photo = profile.get("profile_photo_data");
            if (photo == null || String.valueOf(photo).isBlank()) {
                p.setProfilePhotoData(null);
            } else {
                String dataUrl = String.valueOf(photo);
                if (!dataUrl.matches("^data:image/(jpeg|png);base64,[A-Za-z0-9+/]+=*$") || dataUrl.length() > 1_500_000) {
                    throw new BusinessRuleException("Profile photo must be a JPG or PNG smaller than 1 MB");
                }
                p.setProfilePhotoData(dataUrl);
            }
        }
        personRepository.save(p);
        eventService.emit("student", s.getId(), "STUDENT_PROFILE_UPDATED", Map.of("person_id", p.getId()));
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("first_name", p.getFirstName());
        out.put("last_name", p.getLastName());
        out.put("phone", p.getPhone());
        out.put("profile_photo_data", p.getProfilePhotoData());
        return out;
    }

    @Override
    @Transactional
    public Map<String, Object> updateAlumniCareerStatus(String rawEmail, Map<String, Object> career) {
        String email = ValidationUtils.normalizeEmail(rawEmail);
        Person p = personRepository.findByEmailIgnoreCase(email)
            .orElseThrow(() -> new ResourceNotFoundException("Alumni profile not found"));
        Student s = studentRepository.findByPersonId(p.getId())
            .filter(st -> "GRADUATED".equals(st.getEnrollmentStatus()))
            .orElseThrow(() -> new ForbiddenException("This career profile is available after graduation"));
        Alumni al = alumniRepository.findByStudentId(s.getId())
            .orElseThrow(() -> new ResourceNotFoundException("Alumni profile not found"));

        String status = str(career.get("career_status"));
        if (!List.of("EMPLOYED", "HIGHER_STUDIES", "GOVERNMENT_JOB", "SEEKING_EMPLOYMENT", "OTHER").contains(status)) {
            throw new BusinessRuleException("Choose a career or education status");
        }
        String companyName = str(career.get("company_name"));
        String jobTitle = str(career.get("job_title"));
        String institution = str(career.get("institution_name"));
        String program = str(career.get("study_program"));
        String govDept = str(career.get("government_department"));
        String other = str(career.get("other_details"));

        if ("EMPLOYED".equals(status) && (!ValidationUtils.isValidText(companyName, 2, 120) || !ValidationUtils.isValidText(jobTitle, 2, 120))) {
            throw new BusinessRuleException("Enter your company name and job title");
        }
        if ("HIGHER_STUDIES".equals(status) && (!ValidationUtils.isValidText(institution, 2, 150) || !ValidationUtils.isValidText(program, 2, 150))) {
            throw new BusinessRuleException("Enter your institution and course/program");
        }
        if ("GOVERNMENT_JOB".equals(status) && (!ValidationUtils.isValidText(govDept, 2, 150) || !ValidationUtils.isValidText(jobTitle, 2, 120))) {
            throw new BusinessRuleException("Enter your government department and job title");
        }
        if ("OTHER".equals(status) && !ValidationUtils.isValidText(other, 2, 300)) {
            throw new BusinessRuleException("Describe your current status (2–300 characters)");
        }

        List<CareerHistory> currentEntries = careerHistoryRepository.findByAlumniIdAndIsCurrentTrue(al.getId());
        if ("EMPLOYED".equals(status)) {
            String norm = companyNormalizer.normalize(companyName);
            Company company = companyRepository.findFirstByNormalizedNameOrderByIdAsc(norm).orElseGet(() -> {
                Company c = new Company();
                c.setCompanyName(companyName.trim());
                c.setNormalizedName(norm);
                return companyRepository.save(c);
            });
            for (CareerHistory entry : currentEntries) {
                if (!entry.getCompany().getId().equals(company.getId()) || !entry.getJobTitle().equals(jobTitle.trim())) {
                    entry.setIsCurrent(false);
                    if (entry.getEndDate() == null) entry.setEndDate(LocalDate.now());
                    careerHistoryRepository.save(entry);
                }
            }
            boolean existsMatch = currentEntries.stream().anyMatch(e -> e.getCompany().getId().equals(company.getId()) && e.getJobTitle().equals(jobTitle.trim()));
            if (!existsMatch) {
                CareerHistory ch = new CareerHistory();
                ch.setAlumni(al);
                ch.setCompany(company);
                ch.setJobTitle(jobTitle.trim());
                ch.setEmploymentType("FULL_TIME");
                ch.setStartDate(LocalDate.now());
                ch.setIsCurrent(true);
                ch.setSource("SELF_REPORTED");
                careerHistoryRepository.save(ch);
            }
        } else {
            for (CareerHistory entry : currentEntries) {
                entry.setIsCurrent(false);
                if (entry.getEndDate() == null) entry.setEndDate(LocalDate.now());
                careerHistoryRepository.save(entry);
            }
        }

        al.setCareerStatus(status);
        al.setCompanyName("EMPLOYED".equals(status) ? companyName.trim() : null);
        al.setJobTitle(List.of("EMPLOYED", "GOVERNMENT_JOB").contains(status) ? jobTitle.trim() : null);
        al.setInstitutionName("HIGHER_STUDIES".equals(status) ? institution.trim() : null);
        al.setStudyProgram("HIGHER_STUDIES".equals(status) ? program.trim() : null);
        al.setGovernmentDepartment("GOVERNMENT_JOB".equals(status) ? govDept.trim() : null);
        al.setOtherDetails("OTHER".equals(status) ? other.trim() : null);
        al.setCareerUpdatedAt(Instant.now());
        alumniRepository.save(al);

        eventService.emit("alumni", al.getId(), "ALUMNI_CAREER_STATUS_UPDATED", Map.of("student_id", s.getId(), "career_status", status));
        return Map.of("id", al.getId(), "career_status", al.getCareerStatus());
    }

    @Override
    @Transactional
    public Map<String, Object> updateStudentVolunteering(String rawEmail, String details) {
        if (!ValidationUtils.isValidText(details, 2, 500)) {
            throw new BusinessRuleException("Volunteering details must be 2–500 characters");
        }
        Student s = requireActiveStudent(rawEmail);
        s.setVolunteeringDetails(details.trim());
        studentRepository.save(s);
        eventService.emit("student", s.getId(), "STUDENT_VOLUNTEERING_UPDATED", Map.of("student_id", s.getId()));
        return Map.of("volunteering_details", s.getVolunteeringDetails());
    }

    @Override
    @Transactional
    public List<Map<String, Object>> listStudentVolunteerOpportunities(String rawEmail) {
        Student s = requireActiveStudent(rawEmail);
        Set<Long> joinedIds = new HashSet<>();
        volunteerParticipationRepository.findByStudentId(s.getId()).forEach(vp -> joinedIds.add(vp.getOpportunity().getId()));
        LocalDate today = LocalDate.now();
        return volunteerOpportunityRepository.findAllByOrderByEventDateAsc().stream()
            .filter(opp -> opp.getEligibleDepartment() == null || opp.getEligibleDepartment().isBlank() || opp.getEligibleDepartment().equals(s.getDepartment()))
            .map(opp -> {
                long registered = volunteerParticipationRepository.countByOpportunityId(opp.getId());
                if ((registered >= opp.getVolunteersNeeded() || opp.getEventDate().isBefore(today)) && "OPEN".equals(opp.getStatus())) {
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
                m.put("registered", registered);
                m.put("slots_remaining", Math.max(0, opp.getVolunteersNeeded() - registered));
                m.put("status", opp.getStatus());
                m.put("joined", joinedIds.contains(opp.getId()));
                return m;
            }).toList();
    }

    @Override
    @Transactional
    public Map<String, Object> joinVolunteerOpportunity(String rawEmail, Long opportunityId) {
        Student s = requireActiveStudent(rawEmail);
        VolunteerOpportunity opp = volunteerOpportunityRepository.findById(opportunityId)
            .orElseThrow(() -> new ResourceNotFoundException("Volunteer request not found"));
        if (opp.getEligibleDepartment() != null && !opp.getEligibleDepartment().isBlank() && !opp.getEligibleDepartment().equals(s.getDepartment())) {
            throw new ForbiddenException("You are not eligible for this volunteer request");
        }
        if (volunteerParticipationRepository.existsByOpportunityIdAndStudentId(opp.getId(), s.getId())) {
            throw new ConflictException("You are already registered for this activity");
        }
        long registered = volunteerParticipationRepository.countByOpportunityId(opp.getId());
        if (!"OPEN".equals(opp.getStatus()) || opp.getEventDate().isBefore(LocalDate.now()) || registered >= opp.getVolunteersNeeded()) {
            opp.setStatus("CLOSED");
            volunteerOpportunityRepository.save(opp);
            throw new ConflictException("This volunteer request is closed because all places are filled");
        }
        VolunteerParticipation vp = new VolunteerParticipation();
        vp.setOpportunity(opp);
        vp.setStudent(s);
        vp.setStatus("REGISTERED");
        vp = volunteerParticipationRepository.save(vp);
        if (registered + 1 >= opp.getVolunteersNeeded()) {
            opp.setStatus("CLOSED");
            volunteerOpportunityRepository.save(opp);
        }
        eventService.emit("volunteer_opportunity", opp.getId(), "VOLUNTEER_REGISTERED", Map.of("student_id", s.getId(), "maa_id", s.getMaaId()));
        return Map.of("id", vp.getId(), "opportunity_status", opp.getStatus(), "registered", registered + 1);
    }

    @Override
    @Transactional(readOnly = true)
    public List<Map<String, Object>> listStudentVolunteerActivities(String rawEmail) {
        Student s = requireActiveStudent(rawEmail);
        return volunteerActivityRepository.findByStudentIdOrderByEventDateDescIdDesc(s.getId()).stream().map(act -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", act.getId());
            m.put("activity_name", act.getActivityName());
            m.put("event_date", act.getEventDate().toString());
            m.put("details", act.getDetails());
            m.put("document", act.getDocument() != null ? mapper.toDocumentMap(act.getDocument()) : act.getDocumentMetadata());
            m.put("review_status", act.getReviewStatus());
            m.put("review_reason", act.getReviewReason());
            return m;
        }).toList();
    }

    @Override
    @Transactional
    @SuppressWarnings("unchecked")
    public Map<String, Object> addStudentVolunteerActivity(String rawEmail, Map<String, Object> activity) {
        Student s = requireActiveStudent(rawEmail);
        String name = str(activity.get("activity_name"));
        String details = str(activity.get("details"));
        LocalDate eventDate = ValidationUtils.parseDateOrNull(str(activity.get("event_date")));
        if (!ValidationUtils.isValidText(name, 2, 150)) throw new BusinessRuleException("Enter an activity name (2–150 characters)");
        if (!ValidationUtils.isValidText(details, 2, 500)) throw new BusinessRuleException("Enter activity details (2–500 characters)");
        if (eventDate == null || eventDate.isAfter(LocalDate.now())) {
            throw new BusinessRuleException("Choose a valid activity date that is not in the future");
        }
        VolunteerActivity act = new VolunteerActivity();
        act.setStudent(s);
        act.setActivityName(name.trim());
        act.setEventDate(eventDate);
        act.setDetails(details.trim());
        act.setReviewStatus("PENDING_REVIEW");

        if (activity.get("document_id") != null) {
            try {
                Long docId = Long.parseLong(String.valueOf(activity.get("document_id")));
                documentRepository.findById(docId).ifPresent(doc -> {
                    if (doc.getPerson() != null && doc.getPerson().getId().equals(s.getPerson().getId())) {
                        act.setDocument(doc);
                    }
                });
            } catch (NumberFormatException ignored) {}
        }
        if (activity.get("document") instanceof Map<?, ?> docMeta) {
            act.setDocumentMetadata(new LinkedHashMap<>((Map<String, Object>) docMeta));
        }
        VolunteerActivity saved = volunteerActivityRepository.save(act);
        eventService.emit("student", s.getId(), "VOLUNTEER_ACTIVITY_SUBMITTED", Map.of("activity_id", saved.getId(), "activity_name", saved.getActivityName()));
        return Map.of("id", saved.getId(), "review_status", saved.getReviewStatus());
    }

    private Student requireActiveStudent(String rawEmail) {
        String email = ValidationUtils.normalizeEmail(rawEmail);
        Person p = personRepository.findByEmailIgnoreCase(email)
            .orElseThrow(() -> new ResourceNotFoundException("Active student record not found"));
        return studentRepository.findByPersonId(p.getId())
            .filter(st -> "ACTIVE".equals(st.getEnrollmentStatus()))
            .orElseThrow(() -> new ResourceNotFoundException("Active student record not found"));
    }

    private String str(Object o) { return o == null ? "" : String.valueOf(o); }

    private Double parseDouble(Object o) {
        if (o == null || String.valueOf(o).isBlank()) return null;
        try { return Double.parseDouble(String.valueOf(o)); } catch (NumberFormatException e) { return null; }
    }
}
