package com.campus360.repository;

import com.campus360.entity.AlumniRegistration;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface AlumniRegistrationRepository extends JpaRepository<AlumniRegistration, Long> {
    @EntityGraph(attributePaths = {"person", "student", "student.application"})
    List<AlumniRegistration> findAllByOrderByRegisteredAtDesc();

    @EntityGraph(attributePaths = {"person", "student", "student.application"})
    List<AlumniRegistration> findByRegistrationStatusOrderByRegisteredAtDesc(String status);
}
