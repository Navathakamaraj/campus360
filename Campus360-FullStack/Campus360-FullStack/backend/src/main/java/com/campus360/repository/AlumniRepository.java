package com.campus360.repository;

import com.campus360.entity.Alumni;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface AlumniRepository extends JpaRepository<Alumni, Long> {
    @EntityGraph(attributePaths = {"person", "student", "student.application"})
    List<Alumni> findAllDetailedByOrderByGraduationYearDescIdDesc();

    @EntityGraph(attributePaths = {"person", "student", "student.application"})
    Optional<Alumni> findDetailedById(Long id);

    Optional<Alumni> findByStudentId(Long studentId);
    Optional<Alumni> findByPersonId(Long personId);
    boolean existsByStudentId(Long studentId);
}
