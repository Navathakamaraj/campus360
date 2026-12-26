package com.campus360.mapper;

import com.campus360.entity.*;
import com.campus360.util.ZoneResolver;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.Map;

@Component
public class DomainMapper {

    public Map<String, Object> toCycleMap(AdmissionCycle c) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", c.getId());
        m.put("cycle_name", c.getCycleName());
        m.put("academic_year", c.getAcademicYear());
        m.put("start_date", c.getStartDate() != null ? c.getStartDate().toString() : null);
        m.put("end_date", c.getEndDate() != null ? c.getEndDate().toString() : null);
        m.put("status", c.getStatus());
        m.put("created_at", c.getCreatedAt() != null ? c.getCreatedAt().toString() : null);
        return m;
    }

    public Map<String, Object> toPersonMap(Person p) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", p.getId());
        m.put("first_name", p.getFirstName());
        m.put("last_name", p.getLastName());
        m.put("email", p.getEmail());
        m.put("phone", p.getPhone());
        m.put("date_of_birth", p.getDateOfBirth() != null ? p.getDateOfBirth().toString() : null);
        m.put("gender", p.getGender());
        m.put("profile_photo_data", p.getProfilePhotoData());
        m.put("created_at", p.getCreatedAt() != null ? p.getCreatedAt().toString() : null);
        m.put("updated_at", p.getUpdatedAt() != null ? p.getUpdatedAt().toString() : null);
        return m;
    }

    public Map<String, Object> toDocumentMap(Document d) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", d.getId());
        m.put("person_id", d.getPerson() != null ? d.getPerson().getId() : null);
        m.put("application_id", d.getApplication() != null ? d.getApplication().getId() : null);
        m.put("application_number", d.getApplication() != null ? d.getApplication().getApplicationNumber() : null);
        m.put("owner", d.getPerson() != null ? d.getPerson().getFullName() : "System");
        m.put("doc_type", d.getDocType());
        m.put("label", d.getLabel());
        m.put("file_name", d.getFileName());
        m.put("content_type", d.getContentType());
        m.put("file_size", d.getFileSize());
        m.put("storage_key", d.getStorageKey());
        m.put("upload_status", d.getUploadStatus());
        m.put("review_status", d.getReviewStatus());
        m.put("review_reason", d.getReviewReason());
        m.put("reviewed_at", d.getReviewedAt() != null ? d.getReviewedAt().toString() : null);
        m.put("reviewed_by", d.getReviewedBy() != null ? d.getReviewedBy().getId() : null);
        m.put("uploaded_at", d.getUploadedAt() != null ? d.getUploadedAt().toString() : null);
        return m;
    }

    public Map<String, Object> toStudentMap(Student s, long attendedCount) {
        Map<String, Object> m = new LinkedHashMap<>();
        Application app = s.getApplication();
        String district = app != null ? app.getDistrict() : "";
        if ((district == null || district.isBlank()) && app != null && app.getApplicationData() != null) {
            Object d = app.getApplicationData().get("district");
            district = d != null ? String.valueOf(d) : "";
        }
        ZoneResolver.ZoneInfo zone = ZoneResolver.resolve(district);
        m.put("id", s.getId());
        m.put("person_id", s.getPerson() != null ? s.getPerson().getId() : null);
        m.put("application_id", app != null ? app.getId() : null);
        m.put("application_number", app != null ? app.getApplicationNumber() : null);
        m.put("maa_id", s.getMaaId());
        m.put("name", s.getPerson() != null ? s.getPerson().getFullName() : "-");
        m.put("department", s.getDepartment());
        m.put("admission_date", s.getAdmissionDate() != null ? s.getAdmissionDate().toString() : null);
        m.put("graduation_year", s.getGraduationYear());
        m.put("enrollment_status", s.getEnrollmentStatus());
        m.put("volunteering_details", s.getVolunteeringDetails() != null ? s.getVolunteeringDetails() : "");
        m.put("district", district != null ? district : "");
        m.put("zone", zone != null ? zone.id() : null);
        m.put("zone_label", zone != null ? zone.label() : null);
        m.put("profile_photo_data", s.getPerson() != null ? s.getPerson().getProfilePhotoData() : null);
        m.put("attended", attendedCount);
        m.put("created_at", s.getCreatedAt() != null ? s.getCreatedAt().toString() : null);
        return m;
    }

    public Map<String, Object> toDomainEventMap(DomainEvent e) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", e.getId());
        m.put("event_uuid", e.getEventUuid());
        m.put("aggregate_type", e.getAggregateType());
        m.put("aggregate_id", e.getAggregateId());
        m.put("event_type", e.getEventType());
        m.put("event_data", e.getEventData());
        m.put("event_version", e.getEventVersion());
        m.put("occurred_at", e.getOccurredAt() != null ? e.getOccurredAt().toString() : null);
        m.put("created_at", e.getCreatedAt() != null ? e.getCreatedAt().toString() : null);
        return m;
    }

    public Map<String, Object> toCompanyMap(Company c) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", c.getId());
        m.put("company_name", c.getCompanyName());
        m.put("normalized_name", c.getNormalizedName());
        m.put("industry", c.getIndustry());
        m.put("website", c.getWebsite());
        m.put("created_at", c.getCreatedAt() != null ? c.getCreatedAt().toString() : null);
        return m;
    }

    public Map<String, Object> toCareerMap(CareerHistory ch) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", ch.getId());
        m.put("alumni_id", ch.getAlumni() != null ? ch.getAlumni().getId() : null);
        m.put("company_id", ch.getCompany() != null ? ch.getCompany().getId() : null);
        m.put("company_name", ch.getCompany() != null ? ch.getCompany().getCompanyName() : null);
        m.put("canonical_name", ch.getCompany() != null ? ch.getCompany().getNormalizedName() : null);
        m.put("job_title", ch.getJobTitle());
        m.put("employment_type", ch.getEmploymentType());
        m.put("start_date", ch.getStartDate() != null ? ch.getStartDate().toString() : null);
        m.put("end_date", ch.getEndDate() != null ? ch.getEndDate().toString() : null);
        m.put("is_current", ch.getIsCurrent());
        m.put("source", ch.getSource());
        m.put("created_at", ch.getCreatedAt() != null ? ch.getCreatedAt().toString() : null);
        return m;
    }

    public Map<String, Object> toCollegeEventMap(CollegeEvent e, long marked, long present) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", e.getId());
        m.put("event_name", e.getEventName());
        m.put("description", e.getDescription());
        m.put("event_date", e.getEventDate() != null ? e.getEventDate().toString() : null);
        m.put("location", e.getLocation());
        m.put("marked", marked);
        m.put("present", present);
        m.put("created_at", e.getCreatedAt() != null ? e.getCreatedAt().toString() : null);
        return m;
    }
}
