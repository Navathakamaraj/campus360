package com.campus360.repository;

import com.campus360.entity.EventCheckpoint;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface EventCheckpointRepository extends JpaRepository<EventCheckpoint, Long> {
    Optional<EventCheckpoint> findByConsumerName(String consumerName);
}
