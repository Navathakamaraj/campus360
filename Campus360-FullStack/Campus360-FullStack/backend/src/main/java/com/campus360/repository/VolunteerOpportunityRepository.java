package com.campus360.repository;

import com.campus360.entity.VolunteerOpportunity;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface VolunteerOpportunityRepository extends JpaRepository<VolunteerOpportunity, Long> {
    List<VolunteerOpportunity> findAllByOrderByCreatedAtDesc();
    List<VolunteerOpportunity> findAllByOrderByEventDateAsc();
}
