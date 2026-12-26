package com.campus360.entity;

import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;

@Entity
@Table(
    name = "applications",
    uniqueConstraints = @UniqueConstraint(name = "uq_applications_person_cycle", columnNames = {"person_id", "cycle_id"}),
    indexes = {
        @Index(name = "idx_applications_cycle_status", columnList = "cycle_id, status"),
        @Index(name = "idx_applications_district", columnList = "district"),
        @Index(name = "idx_applications_number", columnList = "application_number")
    }
)
public class Application extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "person_id", nullable = false)
    private Person person;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "cycle_id", nullable = false)
    private AdmissionCycle cycle;

    @Column(name = "application_number", nullable = false, unique = true, length = 40)
    private String applicationNumber;

    @Column(name = "status", nullable = false, length = 30)
    private String status = "SUBMITTED";

    @Column(name = "status_reason", length = 500)
    private String statusReason;

    @Column(name = "district", length = 60)
    private String district;

    @Column(name = "preferred_course", length = 80)
    private String preferredCourse;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "application_data", nullable = false)
    private Map<String, Object> applicationData = new HashMap<>();

    @Column(name = "submitted_at")
    private Instant submittedAt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "reviewed_by")
    private User reviewedBy;

    @Column(name = "resume_token", length = 120)
    private String resumeToken;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Person getPerson() { return person; }
    public void setPerson(Person person) { this.person = person; }
    public AdmissionCycle getCycle() { return cycle; }
    public void setCycle(AdmissionCycle cycle) { this.cycle = cycle; }
    public String getApplicationNumber() { return applicationNumber; }
    public void setApplicationNumber(String applicationNumber) { this.applicationNumber = applicationNumber; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getStatusReason() { return statusReason; }
    public void setStatusReason(String statusReason) { this.statusReason = statusReason; }
    public String getDistrict() { return district; }
    public void setDistrict(String district) { this.district = district; }
    public String getPreferredCourse() { return preferredCourse; }
    public void setPreferredCourse(String preferredCourse) { this.preferredCourse = preferredCourse; }
    public Map<String, Object> getApplicationData() { return applicationData; }
    public void setApplicationData(Map<String, Object> applicationData) { this.applicationData = applicationData != null ? applicationData : new HashMap<>(); }
    public Instant getSubmittedAt() { return submittedAt; }
    public void setSubmittedAt(Instant submittedAt) { this.submittedAt = submittedAt; }
    public User getReviewedBy() { return reviewedBy; }
    public void setReviewedBy(User reviewedBy) { this.reviewedBy = reviewedBy; }
    public String getResumeToken() { return resumeToken; }
    public void setResumeToken(String resumeToken) { this.resumeToken = resumeToken; }
}
