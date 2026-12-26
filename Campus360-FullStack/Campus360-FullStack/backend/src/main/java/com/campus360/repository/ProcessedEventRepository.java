package com.campus360.repository;

import com.campus360.entity.ProcessedEvent;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.Set;

public interface ProcessedEventRepository extends JpaRepository<ProcessedEvent, Long> {
    boolean existsByConsumerNameAndEventUuid(String consumerName, String eventUuid);

    @Query("SELECT p.eventUuid FROM ProcessedEvent p WHERE p.consumerName = :consumerName")
    Set<String> findEventUuidsByConsumerName(@Param("consumerName") String consumerName);
}
