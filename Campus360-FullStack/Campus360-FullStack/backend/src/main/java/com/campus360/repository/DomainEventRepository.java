package com.campus360.repository;

import com.campus360.entity.DomainEvent;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.time.Instant;
import java.util.List;

public interface DomainEventRepository extends JpaRepository<DomainEvent, Long> {

    List<DomainEvent> findTop8ByOrderByIdDesc();

    List<DomainEvent> findByAggregateTypeAndAggregateIdOrderByIdAsc(String aggregateType, Long aggregateId);

    List<DomainEvent> findByAggregateTypeAndAggregateIdAndEventTypeInOrderByIdAsc(
        String aggregateType, Long aggregateId, List<String> eventTypes
    );

    List<DomainEvent> findAllByOrderByIdAsc();

    List<DomainEvent> findByIdGreaterThanOrderByIdAsc(Long id);

    List<DomainEvent> findByOccurredAtGreaterThanEqualOrderByIdAsc(Instant fromTime);

    @Query("""
        SELECT e FROM DomainEvent e
        WHERE (:aggregateType IS NULL OR :aggregateType = '' OR e.aggregateType = :aggregateType)
          AND (:eventType IS NULL OR :eventType = '' OR e.eventType = :eventType)
        ORDER BY e.id DESC
        """)
    Page<DomainEvent> search(
        @Param("aggregateType") String aggregateType,
        @Param("eventType") String eventType,
        Pageable pageable
    );

    @Query("SELECT DISTINCT e.aggregateType FROM DomainEvent e ORDER BY e.aggregateType")
    List<String> findDistinctAggregateTypes();

    @Query("SELECT DISTINCT e.eventType FROM DomainEvent e ORDER BY e.eventType")
    List<String> findDistinctEventTypes();

    @Query("SELECT COALESCE(MAX(e.id), 0) FROM DomainEvent e")
    Long findMaxId();
}
