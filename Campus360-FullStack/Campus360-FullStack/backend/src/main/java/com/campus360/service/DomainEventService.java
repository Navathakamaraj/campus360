package com.campus360.service;

import com.campus360.entity.DomainEvent;
import java.time.Instant;
import java.util.List;
import java.util.Map;

public interface DomainEventService {
    DomainEvent emit(String aggregateType, Long aggregateId, String eventType, Map<String, Object> eventData);
    DomainEvent appendManualEvent(String eventName, Instant occurredAt, String description, Long userId);
    Map<String, Object> listEvents(String aggregateType, String eventType, int page, int pageSize);
    List<Map<String, Object>> listConsumers();
    Map<String, Object> replay(String consumerName, String mode, String fromTime);
    List<DomainEvent> eventsForPerson(Long personId);
}
