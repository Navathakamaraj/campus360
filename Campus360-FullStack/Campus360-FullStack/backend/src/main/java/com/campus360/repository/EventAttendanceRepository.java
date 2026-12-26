package com.campus360.repository;

import com.campus360.entity.EventAttendance;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface EventAttendanceRepository extends JpaRepository<EventAttendance, Long> {
    List<EventAttendance> findByEventId(Long eventId);
    Optional<EventAttendance> findByEventIdAndStudentId(Long eventId, Long studentId);
    long countByStudentIdAndAttendanceStatus(Long studentId, String attendanceStatus);

    @EntityGraph(attributePaths = {"event"})
    List<EventAttendance> findByStudentIdOrderByMarkedAtDesc(Long studentId);
}
