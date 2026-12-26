package com.campus360.entity;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "alumni", indexes = {
    @Index(name = "idx_alumni_grad_year", columnList = "graduation_year"),
    @Index(name = "idx_alumni_career_status", columnList = "career_status")
})
public class Alumni extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "person_id", nullable = false, unique = true)
    private Person person;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "student_id", nullable = false, unique = true)
    private Student student;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "registration_id", unique = true)
    private AlumniRegistration registration;

    @Column(name = "graduation_year", nullable = false)
    private Integer graduationYear;

    @Column(name = "department", nullable = false, length = 80)
    private String department;

    @Column(name = "alumni_status", nullable = false, length = 20)
    private String alumniStatus = "ACTIVE";

    @Column(name = "career_status", length = 30)
    private String careerStatus = "SEEKING_EMPLOYMENT";

    @Column(name = "company_name", length = 160)
    private String companyName;

    @Column(name = "job_title", length = 160)
    private String jobTitle;

    @Column(name = "institution_name", length = 160)
    private String institutionName;

    @Column(name = "study_program", length = 160)
    private String studyProgram;

    @Column(name = "government_department", length = 160)
    private String governmentDepartment;

    @Column(name = "other_details", length = 300)
    private String otherDetails;

    @Column(name = "career_updated_at")
    private Instant careerUpdatedAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Person getPerson() { return person; }
    public void setPerson(Person person) { this.person = person; }
    public Student getStudent() { return student; }
    public void setStudent(Student student) { this.student = student; }
    public AlumniRegistration getRegistration() { return registration; }
    public void setRegistration(AlumniRegistration registration) { this.registration = registration; }
    public Integer getGraduationYear() { return graduationYear; }
    public void setGraduationYear(Integer graduationYear) { this.graduationYear = graduationYear; }
    public String getDepartment() { return department; }
    public void setDepartment(String department) { this.department = department; }
    public String getAlumniStatus() { return alumniStatus; }
    public void setAlumniStatus(String alumniStatus) { this.alumniStatus = alumniStatus; }
    public String getCareerStatus() { return careerStatus; }
    public void setCareerStatus(String careerStatus) { this.careerStatus = careerStatus; }
    public String getCompanyName() { return companyName; }
    public void setCompanyName(String companyName) { this.companyName = companyName; }
    public String getJobTitle() { return jobTitle; }
    public void setJobTitle(String jobTitle) { this.jobTitle = jobTitle; }
    public String getInstitutionName() { return institutionName; }
    public void setInstitutionName(String institutionName) { this.institutionName = institutionName; }
    public String getStudyProgram() { return studyProgram; }
    public void setStudyProgram(String studyProgram) { this.studyProgram = studyProgram; }
    public String getGovernmentDepartment() { return governmentDepartment; }
    public void setGovernmentDepartment(String governmentDepartment) { this.governmentDepartment = governmentDepartment; }
    public String getOtherDetails() { return otherDetails; }
    public void setOtherDetails(String otherDetails) { this.otherDetails = otherDetails; }
    public Instant getCareerUpdatedAt() { return careerUpdatedAt; }
    public void setCareerUpdatedAt(Instant careerUpdatedAt) { this.careerUpdatedAt = careerUpdatedAt; }
}
