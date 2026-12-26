package com.campus360.repository;

import com.campus360.entity.CareerHistory;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface CareerHistoryRepository extends JpaRepository<CareerHistory, Long> {
    @EntityGraph(attributePaths = {"company"})
    List<CareerHistory> findByAlumniIdOrderByStartDateDescIdDesc(Long alumniId);

    @EntityGraph(attributePaths = {"company"})
    List<CareerHistory> findByAlumniIdAndIsCurrentTrue(Long alumniId);

    List<CareerHistory> findByCompanyIdIn(List<Long> companyIds);
}
