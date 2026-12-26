package com.campus360.repository;

import com.campus360.entity.VolunteerParticipation;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface VolunteerParticipationRepository extends JpaRepository<VolunteerParticipation, Long> {
    @EntityGraph(attributePaths = {"student", "student.person", "student.application"})
    List<VolunteerParticipation> findByOpportunityId(Long opportunityId);
    List<VolunteerParticipation> findByStudentId(Long studentId);
    long countByOpportunityId(Long opportunityId);
    boolean existsByOpportunityIdAndStudentId(Long opportunityId, Long studentId);
}
