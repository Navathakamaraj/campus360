package com.campus360.entity;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(
    name = "volunteer_participations",
    uniqueConstraints = @UniqueConstraint(name = "uq_vol_part_opp_student", columnNames = {"opportunity_id", "student_id"})
)
public class VolunteerParticipation extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "opportunity_id", nullable = false)
    private VolunteerOpportunity opportunity;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "student_id", nullable = false)
    private Student student;

    @Column(name = "status", nullable = false, length = 20)
    private String status = "REGISTERED";

    @Column(name = "joined_at", nullable = false)
    private Instant joinedAt = Instant.now();

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public VolunteerOpportunity getOpportunity() { return opportunity; }
    public void setOpportunity(VolunteerOpportunity opportunity) { this.opportunity = opportunity; }
    public Student getStudent() { return student; }
    public void setStudent(Student student) { this.student = student; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public Instant getJoinedAt() { return joinedAt; }
    public void setJoinedAt(Instant joinedAt) { this.joinedAt = joinedAt; }
}
