package com.campus360.entity;

import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Map;

@Entity
@Table(name = "volunteer_activities", indexes = {
    @Index(name = "idx_vol_act_student", columnList = "student_id"),
    @Index(name = "idx_vol_act_status", columnList = "review_status")
})
public class VolunteerActivity extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "student_id", nullable = false)
    private Student student;

    @Column(name = "activity_name", nullable = false, length = 150)
    private String activityName;

    @Column(name = "event_date", nullable = false)
    private LocalDate eventDate;

    @Column(name = "details", nullable = false, length = 500)
    private String details;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "document_id", unique = true)
    private Document document;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "document_metadata")
    private Map<String, Object> documentMetadata;

    @Column(name = "review_status", nullable = false, length = 30)
    private String reviewStatus = "PENDING_REVIEW";

    @Column(name = "review_reason", length = 300)
    private String reviewReason;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "reviewed_by")
    private User reviewedBy;

    @Column(name = "reviewed_at")
    private Instant reviewedAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Student getStudent() { return student; }
    public void setStudent(Student student) { this.student = student; }
    public String getActivityName() { return activityName; }
    public void setActivityName(String activityName) { this.activityName = activityName; }
    public LocalDate getEventDate() { return eventDate; }
    public void setEventDate(LocalDate eventDate) { this.eventDate = eventDate; }
    public String getDetails() { return details; }
    public void setDetails(String details) { this.details = details; }
    public Document getDocument() { return document; }
    public void setDocument(Document document) { this.document = document; }
    public Map<String, Object> getDocumentMetadata() { return documentMetadata; }
    public void setDocumentMetadata(Map<String, Object> documentMetadata) { this.documentMetadata = documentMetadata; }
    public String getReviewStatus() { return reviewStatus; }
    public void setReviewStatus(String reviewStatus) { this.reviewStatus = reviewStatus; }
    public String getReviewReason() { return reviewReason; }
    public void setReviewReason(String reviewReason) { this.reviewReason = reviewReason; }
    public User getReviewedBy() { return reviewedBy; }
    public void setReviewedBy(User reviewedBy) { this.reviewedBy = reviewedBy; }
    public Instant getReviewedAt() { return reviewedAt; }
    public void setReviewedAt(Instant reviewedAt) { this.reviewedAt = reviewedAt; }
}
