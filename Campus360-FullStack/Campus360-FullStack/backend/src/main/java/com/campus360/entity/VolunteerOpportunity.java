package com.campus360.entity;

import jakarta.persistence.*;
import java.time.LocalDate;

@Entity
@Table(name = "volunteer_opportunities", indexes = {
    @Index(name = "idx_vol_opp_status_date", columnList = "status, event_date")
})
public class VolunteerOpportunity extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "title", nullable = false, length = 120)
    private String title;

    @Column(name = "description", nullable = false, length = 500)
    private String description;

    @Column(name = "event_date", nullable = false)
    private LocalDate eventDate;

    @Column(name = "location", nullable = false, length = 120)
    private String location;

    @Column(name = "volunteers_needed", nullable = false)
    private Integer volunteersNeeded;

    @Column(name = "eligible_department", length = 80)
    private String eligibleDepartment;

    @Column(name = "status", nullable = false, length = 20)
    private String status = "OPEN";

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public LocalDate getEventDate() { return eventDate; }
    public void setEventDate(LocalDate eventDate) { this.eventDate = eventDate; }
    public String getLocation() { return location; }
    public void setLocation(String location) { this.location = location; }
    public Integer getVolunteersNeeded() { return volunteersNeeded; }
    public void setVolunteersNeeded(Integer volunteersNeeded) { this.volunteersNeeded = volunteersNeeded; }
    public String getEligibleDepartment() { return eligibleDepartment; }
    public void setEligibleDepartment(String eligibleDepartment) { this.eligibleDepartment = eligibleDepartment; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
}
