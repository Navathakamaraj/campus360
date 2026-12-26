package com.campus360.entity;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(
    name = "processed_events",
    uniqueConstraints = @UniqueConstraint(name = "uq_processed_events_consumer_uuid", columnNames = {"consumer_name", "event_uuid"}),
    indexes = @Index(name = "idx_processed_events_consumer", columnList = "consumer_name")
)
public class ProcessedEvent {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "consumer_name", nullable = false, length = 80)
    private String consumerName;

    @Column(name = "event_uuid", nullable = false, length = 36)
    private String eventUuid;

    @Column(name = "processed_at", nullable = false)
    private Instant processedAt = Instant.now();

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getConsumerName() { return consumerName; }
    public void setConsumerName(String consumerName) { this.consumerName = consumerName; }
    public String getEventUuid() { return eventUuid; }
    public void setEventUuid(String eventUuid) { this.eventUuid = eventUuid; }
    public Instant getProcessedAt() { return processedAt; }
    public void setProcessedAt(Instant processedAt) { this.processedAt = processedAt; }
}
