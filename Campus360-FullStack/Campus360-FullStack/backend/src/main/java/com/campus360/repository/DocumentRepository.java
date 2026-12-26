package com.campus360.repository;

import com.campus360.entity.Document;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.List;
import java.util.Optional;

public interface DocumentRepository extends JpaRepository<Document, Long> {

    List<Document> findByApplicationIdOrderByIdAsc(Long applicationId);

    List<Document> findByPersonIdOrderByIdDesc(Long personId);

    Optional<Document> findByIdAndApplicationId(Long id, Long applicationId);

    Optional<Document> findByApplicationIdAndDocType(Long applicationId, String docType);

    @EntityGraph(attributePaths = {"person", "application"})
    @Query("""
        SELECT d FROM Document d
        LEFT JOIN d.person p
        LEFT JOIN d.application a
        WHERE (:uploadStatus IS NULL OR :uploadStatus = '' OR d.uploadStatus = :uploadStatus)
          AND (:search IS NULL OR :search = ''
               OR LOWER(d.fileName) LIKE LOWER(CONCAT('%', :search, '%'))
               OR LOWER(COALESCE(d.label, '')) LIKE LOWER(CONCAT('%', :search, '%'))
               OR LOWER(COALESCE(CONCAT(p.firstName, ' ', p.lastName), '')) LIKE LOWER(CONCAT('%', :search, '%'))
               OR LOWER(COALESCE(a.applicationNumber, '')) LIKE LOWER(CONCAT('%', :search, '%')))
        ORDER BY d.id DESC
        """)
    Page<Document> search(
        @Param("uploadStatus") String uploadStatus,
        @Param("search") String search,
        Pageable pageable
    );
}
