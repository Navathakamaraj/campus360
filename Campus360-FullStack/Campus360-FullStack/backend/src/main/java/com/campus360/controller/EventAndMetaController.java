package com.campus360.controller;

import com.campus360.dto.DomainDtos.AppendEventRequest;
import com.campus360.dto.DomainDtos.ReplayRequest;
import com.campus360.exception.BusinessRuleException;
import com.campus360.mapper.DomainMapper;
import com.campus360.repository.DomainEventRepository;
import com.campus360.repository.StudentRepository;
import com.campus360.security.AuthenticatedPrincipal;
import com.campus360.security.SecurityUtils;
import com.campus360.service.DomainEventService;
import com.campus360.util.DistrictConstants;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.*;

@RestController
@Tag(name = "Domain Events & Meta", description = "Append-only event log, consumer replay, and platform metadata")
public class EventAndMetaController {

    private final DomainEventService eventService;
    private final DomainEventRepository eventRepository;
    private final StudentRepository studentRepository;
    private final DomainMapper mapper;

    public EventAndMetaController(
        DomainEventService eventService,
        DomainEventRepository eventRepository,
        StudentRepository studentRepository,
        DomainMapper mapper
    ) {
        this.eventService = eventService;
        this.eventRepository = eventRepository;
        this.studentRepository = studentRepository;
        this.mapper = mapper;
    }

    @GetMapping("/admin/events")
    public Map<String, Object> listEvents(
        @RequestParam(name = "aggregate_type", required = false) String aggregateType,
        @RequestParam(name = "event_type", required = false) String eventType,
        @RequestParam(defaultValue = "1") int page,
        @RequestParam(defaultValue = "25") int pageSize
    ) {
        return eventService.listEvents(aggregateType, eventType, page, pageSize);
    }

    @PostMapping("/admin/events")
    public ResponseEntity<Map<String, Object>> appendEvent(@RequestBody AppendEventRequest req) {
        AuthenticatedPrincipal staff = SecurityUtils.requireStaff();
        Instant occurred;
        try {
            occurred = Instant.parse(req.occurred_at());
        } catch (Exception e) {
            throw new BusinessRuleException("Pick the date and time");
        }
        return ResponseEntity.status(HttpStatus.CREATED)
            .body(mapper.toDomainEventMap(eventService.appendManualEvent(req.event_name(), occurred, req.description(), staff.getUserId())));
    }

    @GetMapping("/admin/events/consumers")
    public List<Map<String, Object>> listConsumers() {
        return eventService.listConsumers();
    }

    @PostMapping("/admin/events/replay")
    public Map<String, Object> replay(@RequestBody ReplayRequest req) {
        return eventService.replay(req.consumer_name(), req.mode(), req.from_time());
    }

    @GetMapping({"/admin/meta", "/public/meta"})
    public Map<String, Object> meta() {
        Set<String> depts = new TreeSet<>(DistrictConstants.COURSE_DEPARTMENTS);
        depts.addAll(studentRepository.findDistinctDepartments());
        return Map.of(
            "districts", DistrictConstants.DISTRICTS,
            "departments", new ArrayList<>(depts),
            "aggregate_types", eventRepository.findDistinctAggregateTypes(),
            "event_types", eventRepository.findDistinctEventTypes()
        );
    }
}
