package com.campus360.repository;

import com.campus360.entity.AdmissionCycle;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface AdmissionCycleRepository extends JpaRepository<AdmissionCycle, Long> {
    Optional<AdmissionCycle> findFirstByStatusOrderByIdDesc(String status);
    boolean existsByAcademicYear(String academicYear);
    boolean existsByStatusAndIdNot(String status, Long id);
    List<AdmissionCycle> findAllByOrderByIdDesc();
}
