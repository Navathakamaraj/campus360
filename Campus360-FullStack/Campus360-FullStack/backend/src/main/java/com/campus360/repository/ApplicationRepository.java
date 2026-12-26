package com.campus360.repository;

import com.campus360.entity.Application;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.List;
import java.util.Optional;

public interface ApplicationRepository extends JpaRepository<Application, Long> {

    @EntityGraph(attributePaths = {"person", "cycle", "reviewedBy"})
    Optional<Application> findDetailedById(Long id);

    Optional<Application> findByApplicationNumberIgnoreCase(String applicationNumber);

    List<Application> findByPersonIdOrderByIdDesc(Long personId);

    boolean existsByPersonIdAndCycleIdAndStatusNot(Long personId, Long cycleId, String status);

    Optional<Application> findByPersonIdAndCycleId(Long personId, Long cycleId);

    long countByCycleId(Long cycleId);

    long countByCycleIdAndStatus(Long cycleId, String status);

    long countByCycleIdAndStatusNot(Long cycleId, String status);

    @EntityGraph(attributePaths = {"person", "cycle"})
    @Query("""
        SELECT a FROM Application a
        WHERE (:cycleId IS NULL OR a.cycle.id = :cycleId)
          AND (:status IS NULL OR :status = '' OR a.status = :status)
          AND (:district IS NULL OR :district = '' OR LOWER(COALESCE(a.district, '')) = LOWER(:district))
          AND (:search IS NULL OR :search = ''
               OR LOWER(a.applicationNumber) LIKE LOWER(CONCAT('%', :search, '%'))
               OR LOWER(CONCAT(a.person.firstName, ' ', a.person.lastName)) LIKE LOWER(CONCAT('%', :search, '%'))
               OR LOWER(a.person.email) LIKE LOWER(CONCAT('%', :search, '%'))
               OR LOWER(COALESCE(a.person.phone, '')) LIKE LOWER(CONCAT('%', :search, '%')))
        ORDER BY a.id DESC
        """)
    Page<Application> search(
        @Param("cycleId") Long cycleId,
        @Param("status") String status,
        @Param("district") String district,
        @Param("search") String search,
        Pageable pageable
    );

    @Query("""
        SELECT a.id FROM Application a
        WHERE (:cycleId IS NULL OR a.cycle.id = :cycleId)
          AND (:status IS NULL OR :status = '' OR a.status = :status)
          AND (:district IS NULL OR :district = '' OR LOWER(COALESCE(a.district, '')) = LOWER(:district))
          AND (:search IS NULL OR :search = ''
               OR LOWER(a.applicationNumber) LIKE LOWER(CONCAT('%', :search, '%'))
               OR LOWER(CONCAT(a.person.firstName, ' ', a.person.lastName)) LIKE LOWER(CONCAT('%', :search, '%'))
               OR LOWER(a.person.email) LIKE LOWER(CONCAT('%', :search, '%'))
               OR LOWER(COALESCE(a.person.phone, '')) LIKE LOWER(CONCAT('%', :search, '%')))
        ORDER BY a.id DESC
        """)
    List<Long> findMatchingIds(
        @Param("cycleId") Long cycleId,
        @Param("status") String status,
        @Param("district") String district,
        @Param("search") String search
    );

    @EntityGraph(attributePaths = {"person", "cycle"})
    List<Application> findByStatusOrderByUpdatedAtDesc(String status);
}
