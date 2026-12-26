package com.campus360.entity;

import jakarta.persistence.*;
import java.time.LocalDate;

@Entity
@Table(name = "students", indexes = {
    @Index(name = "idx_students_status", columnList = "enrollment_status"),
    @Index(name = "idx_students_department", columnList = "department"),
    @Index(name = "idx_students_maa_id", columnList = "maa_id")
})
public class Student extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "person_id", nullable = false, unique = true)
    private Person person;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "application_id", unique = true)
    private Application application;

    @Column(name = "maa_id", nullable = false, unique = true, length = 30)
    private String maaId;

    @Column(name = "admission_date", nullable = false)
    private LocalDate admissionDate;

    @Column(name = "department", nullable = false, length = 80)
    private String department;

    @Column(name = "enrollment_status", nullable = false, length = 30)
    private String enrollmentStatus = "ACTIVE";

    @Column(name = "graduation_year")
    private Integer graduationYear;

    @Column(name = "volunteering_details", columnDefinition = "TEXT")
    private String volunteeringDetails = "";

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Person getPerson() { return person; }
    public void setPerson(Person person) { this.person = person; }
    public Application getApplication() { return application; }
    public void setApplication(Application application) { this.application = application; }
    public String getMaaId() { return maaId; }
    public void setMaaId(String maaId) { this.maaId = maaId; }
    public LocalDate getAdmissionDate() { return admissionDate; }
    public void setAdmissionDate(LocalDate admissionDate) { this.admissionDate = admissionDate; }
    public String getDepartment() { return department; }
    public void setDepartment(String department) { this.department = department; }
    public String getEnrollmentStatus() { return enrollmentStatus; }
    public void setEnrollmentStatus(String enrollmentStatus) { this.enrollmentStatus = enrollmentStatus; }
    public Integer getGraduationYear() { return graduationYear; }
    public void setGraduationYear(Integer graduationYear) { this.graduationYear = graduationYear; }
    public String getVolunteeringDetails() { return volunteeringDetails; }
    public void setVolunteeringDetails(String volunteeringDetails) { this.volunteeringDetails = volunteeringDetails; }
}
