package com.campus360.repository;

import com.campus360.entity.VolunteerActivity;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface VolunteerActivityRepository extends JpaRepository<VolunteerActivity, Long> {
    @EntityGraph(attributePaths = {"document"})
    List<VolunteerActivity> findByStudentIdOrderByEventDateDescIdDesc(Long studentId);

    @EntityGraph(attributePaths = {"student", "student.person", "student.application", "document"})
    List<VolunteerActivity> findAllByOrderByEventDateDescIdDesc();

    long countByStudentIdAndReviewStatus(Long studentId, String reviewStatus);
}
