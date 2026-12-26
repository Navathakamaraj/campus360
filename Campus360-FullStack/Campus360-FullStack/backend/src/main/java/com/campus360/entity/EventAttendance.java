package com.campus360.entity;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(
    name = "event_attendance",
    uniqueConstraints = @UniqueConstraint(name = "uq_event_attendance_event_student", columnNames = {"event_id", "student_id"}),
    indexes = {
        @Index(name = "idx_attendance_event", columnList = "event_id"),
        @Index(name = "idx_attendance_student", columnList = "student_id")
    }
)
public class EventAttendance extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "event_id", nullable = false)
    private CollegeEvent event;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "student_id", nullable = false)
    private Student student;

    @Column(name = "attendance_status", nullable = false, length = 20)
    private String attendanceStatus;

    @Column(name = "mark_method", nullable = false, length = 20)
    private String markMethod = "MANUAL";

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "marked_by")
    private User markedBy;

    @Column(name = "marked_at", nullable = false)
    private Instant markedAt = Instant.now();

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public CollegeEvent getEvent() { return event; }
    public void setEvent(CollegeEvent event) { this.event = event; }
    public Student getStudent() { return student; }
    public void setStudent(Student student) { this.student = student; }
    public String getAttendanceStatus() { return attendanceStatus; }
    public void setAttendanceStatus(String attendanceStatus) { this.attendanceStatus = attendanceStatus; }
    public String getMarkMethod() { return markMethod; }
    public void setMarkMethod(String markMethod) { this.markMethod = markMethod; }
    public User getMarkedBy() { return markedBy; }
    public void setMarkedBy(User markedBy) { this.markedBy = markedBy; }
    public Instant getMarkedAt() { return markedAt; }
    public void setMarkedAt(Instant markedAt) { this.markedAt = markedAt; }
}
