package com.campus360.entity;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "event_checkpoints")
public class EventCheckpoint {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "consumer_name", nullable = false, unique = true, length = 80)
    private String consumerName;

    @Column(name = "last_processed_event_id", nullable = false)
    private Long lastProcessedEventId = 0L;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt = Instant.now();

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getConsumerName() { return consumerName; }
    public void setConsumerName(String consumerName) { this.consumerName = consumerName; }
    public Long getLastProcessedEventId() { return lastProcessedEventId; }
    public void setLastProcessedEventId(Long lastProcessedEventId) { this.lastProcessedEventId = lastProcessedEventId; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
