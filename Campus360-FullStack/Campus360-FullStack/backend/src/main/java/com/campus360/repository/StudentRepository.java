package com.campus360.repository;

import com.campus360.entity.Student;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import java.util.List;
import java.util.Optional;

public interface StudentRepository extends JpaRepository<Student, Long> {
    @EntityGraph(attributePaths = {"person", "application"})
    List<Student> findAllDetailedByOrderByIdDesc();

    @EntityGraph(attributePaths = {"person", "application"})
    Optional<Student> findDetailedByMaaIdIgnoreCase(String maaId);

    @EntityGraph(attributePaths = {"person", "application"})
    Optional<Student> findByPersonId(Long personId);

    Optional<Student> findByApplicationId(Long applicationId);

    boolean existsByPersonId(Long personId);

    long countByEnrollmentStatus(String enrollmentStatus);

    @EntityGraph(attributePaths = {"person", "application"})
    List<Student> findByEnrollmentStatusOrderByIdDesc(String enrollmentStatus);

    @EntityGraph(attributePaths = {"person", "application"})
    List<Student> findByEnrollmentStatusAndGraduationYearLessThanEqual(String enrollmentStatus, Integer graduationYear);

    @Query("SELECT DISTINCT s.department FROM Student s WHERE s.department IS NOT NULL ORDER BY s.department")
    List<String> findDistinctDepartments();
}
