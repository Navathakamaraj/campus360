package com.campus360.service.impl;

import com.campus360.entity.*;
import com.campus360.exception.BusinessRuleException;
import com.campus360.exception.ResourceNotFoundException;
import com.campus360.mapper.DomainMapper;
import com.campus360.repository.*;
import com.campus360.service.DomainEventService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.*;

@Service
public class DomainEventServiceImpl implements DomainEventService {

    private static final long REPLAY_LOOKBACK = 200L;

    private final DomainEventRepository eventRepository;
    private final EventCheckpointRepository checkpointRepository;
    private final ProcessedEventRepository processedEventRepository;
    private final ApplicationRepository applicationRepository;
    private final StudentRepository studentRepository;
    private final AlumniRepository alumniRepository;
    private final AlumniRegistrationRepository alumniRegistrationRepository;
    private final DocumentRepository documentRepository;
    private final DomainMapper mapper;

    public DomainEventServiceImpl(
        DomainEventRepository eventRepository,
        EventCheckpointRepository checkpointRepository,
        ProcessedEventRepository processedEventRepository,
        ApplicationRepository applicationRepository,
        StudentRepository studentRepository,
        AlumniRepository alumniRepository,
        AlumniRegistrationRepository alumniRegistrationRepository,
        DocumentRepository documentRepository,
        DomainMapper mapper
    ) {
        this.eventRepository = eventRepository;
        this.checkpointRepository = checkpointRepository;
        this.processedEventRepository = processedEventRepository;
        this.applicationRepository = applicationRepository;
        this.studentRepository = studentRepository;
        this.alumniRepository = alumniRepository;
        this.alumniRegistrationRepository = alumniRegistrationRepository;
        this.documentRepository = documentRepository;
        this.mapper = mapper;
    }

    @Override
    @Transactional
    public DomainEvent emit(String aggregateType, Long aggregateId, String eventType, Map<String, Object> eventData) {
        DomainEvent e = new DomainEvent();
        e.setEventUuid(UUID.randomUUID().toString());
        e.setAggregateType(aggregateType);
        e.setAggregateId(aggregateId != null ? aggregateId : 0L);
        e.setEventType(eventType);
        e.setEventData(eventData != null ? new LinkedHashMap<>(eventData) : new LinkedHashMap<>());
        e.setEventVersion(1);
        e.setOccurredAt(Instant.now());
        e.setCreatedAt(Instant.now());
        return eventRepository.save(e);
    }

    @Override
    @Transactional
    public DomainEvent appendManualEvent(String eventName, Instant occurredAt, String description, Long userId) {
        if (eventName == null || eventName.isBlank()) throw new BusinessRuleException("Event name is required");
        if (occurredAt == null) throw new BusinessRuleException("Pick the date and time");
        if (description == null || description.isBlank()) throw new BusinessRuleException("Description is required");
        String type = eventName.trim().toUpperCase(Locale.ROOT)
            .replaceAll("[^A-Z0-9]+", "_")
            .replaceAll("^_+|_+$", "");
        if (type.isEmpty()) type = "MANUAL_EVENT";
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("event_name", eventName.trim());
        data.put("description", description.trim());
        data.put("added_by", userId != null ? userId : 0L);
        DomainEvent e = new DomainEvent();
        e.setEventUuid(UUID.randomUUID().toString());
        e.setAggregateType("manual");
        e.setAggregateId(userId != null ? userId : 0L);
        e.setEventType(type);
        e.setEventData(data);
        e.setEventVersion(1);
        e.setOccurredAt(occurredAt);
        e.setCreatedAt(Instant.now());
        return eventRepository.save(e);
    }

    @Override
    @Transactional(readOnly = true)
    public Map<String, Object> listEvents(String aggregateType, String eventType, int page, int pageSize) {
        int safePage = Math.max(1, page);
        int safeSize = Math.min(200, Math.max(1, pageSize));
        Page<DomainEvent> result = eventRepository.search(aggregateType, eventType, PageRequest.of(safePage - 1, safeSize));
        Map<String, Object> response = new LinkedHashMap<>();
        response.put("items", result.getContent().stream().map(mapper::toDomainEventMap).toList());
        response.put("total", result.getTotalElements());
        response.put("page", safePage);
        response.put("pageSize", safeSize);
        return response;
    }

    @Override
    @Transactional(readOnly = true)
    public List<Map<String, Object>> listConsumers() {
        long maxId = eventRepository.findMaxId();
        List<DomainEvent> all = eventRepository.findAllByOrderByIdAsc();
        return checkpointRepository.findAll().stream().map(cp -> {
            Set<String> done = processedEventRepository.findEventUuidsByConsumerName(cp.getConsumerName());
            long pending = all.stream().filter(e -> !done.contains(e.getEventUuid())).count();
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", cp.getId());
            m.put("consumer_name", cp.getConsumerName());
            m.put("last_processed_event_id", cp.getLastProcessedEventId());
            m.put("updated_at", cp.getUpdatedAt() != null ? cp.getUpdatedAt().toString() : null);
            m.put("max_event_id", maxId);
            m.put("pending", pending);
            return m;
        }).toList();
    }

    @Override
    @Transactional
    public Map<String, Object> replay(String consumerName, String mode, String fromTime) {
        EventCheckpoint cp = checkpointRepository.findByConsumerName(consumerName)
            .orElseThrow(() -> new ResourceNotFoundException("Unknown consumer: " + consumerName));

        List<DomainEvent> candidates;
        if ("start".equalsIgnoreCase(mode)) {
            candidates = eventRepository.findAllByOrderByIdAsc();
        } else if ("time".equalsIgnoreCase(mode)) {
            if (fromTime == null || fromTime.isBlank()) throw new BusinessRuleException("Pick a start time");
            Instant parsed;
            try {
                parsed = Instant.parse(fromTime.endsWith("Z") ? fromTime : fromTime + ":00Z");
            } catch (Exception ex) {
                try {
                    parsed = java.time.LocalDateTime.parse(fromTime).atZone(java.time.ZoneOffset.UTC).toInstant();
                } catch (Exception ex2) {
                    throw new BusinessRuleException("Invalid start time format");
                }
            }
            candidates = eventRepository.findByOccurredAtGreaterThanEqualOrderByIdAsc(parsed);
        } else {
            long minId = Math.max(0L, cp.getLastProcessedEventId() - REPLAY_LOOKBACK);
            candidates = eventRepository.findByIdGreaterThanOrderByIdAsc(minId);
        }

        Set<String> done = new HashSet<>(processedEventRepository.findEventUuidsByConsumerName(consumerName));
        int processed = 0;
        int skipped = 0;
        List<Long> processedIds = new ArrayList<>();
        long maxSeenId = cp.getLastProcessedEventId();

        for (DomainEvent e : candidates) {
            if (e.getId() > maxSeenId) maxSeenId = e.getId();
            if (done.contains(e.getEventUuid())) {
                skipped++;
                continue;
            }
            ProcessedEvent pe = new ProcessedEvent();
            pe.setConsumerName(consumerName);
            pe.setEventUuid(e.getEventUuid());
            pe.setProcessedAt(Instant.now());
            processedEventRepository.save(pe);
            done.add(e.getEventUuid());
            processed++;
            if (processedIds.size() < 20) processedIds.add(e.getId());
        }

        cp.setLastProcessedEventId(maxSeenId);
        cp.setUpdatedAt(Instant.now());
        checkpointRepository.save(cp);

        Map<String, Object> res = new LinkedHashMap<>();
        res.put("scanned", candidates.size());
        res.put("processed", processed);
        res.put("skipped_duplicates", skipped);
        res.put("processed_ids", processedIds);
        return res;
    }

    @Override
    @Transactional(readOnly = true)
    public List<DomainEvent> eventsForPerson(Long personId) {
        Set<String> keys = new HashSet<>();
        keys.add("person:" + personId);
        applicationRepository.findByPersonIdOrderByIdDesc(personId).forEach(a -> keys.add("application:" + a.getId()));
        studentRepository.findByPersonId(personId).ifPresent(s -> keys.add("student:" + s.getId()));
        alumniRegistrationRepository.findAllByOrderByRegisteredAtDesc().stream()
            .filter(r -> r.getPerson() != null && personId.equals(r.getPerson().getId()))
            .forEach(r -> keys.add("alumni_registration:" + r.getId()));
        alumniRepository.findByPersonId(personId).ifPresent(a -> keys.add("alumni:" + a.getId()));
        documentRepository.findByPersonIdOrderByIdDesc(personId).forEach(d -> keys.add("document:" + d.getId()));

        return eventRepository.findAllByOrderByIdAsc().stream()
            .filter(e -> keys.contains(e.getAggregateType() + ":" + e.getAggregateId()))
            .sorted(Comparator.comparing(DomainEvent::getOccurredAt).thenComparing(DomainEvent::getId))
            .toList();
    }
}
