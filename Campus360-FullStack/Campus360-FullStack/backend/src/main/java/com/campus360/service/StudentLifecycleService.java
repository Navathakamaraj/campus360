package com.campus360.service;

import com.campus360.dto.DomainDtos.*;
import com.campus360.dto.PageResponse;
import java.util.List;
import java.util.Map;

public interface StudentLifecycleService {
    PageResponse<Map<String, Object>> listStudents(String search, String enrollmentStatus, String department, String zone, int page, int pageSize);
    Map<String, Object> lookupStudentByMaaId(String maaId);
    Map<String, Object> graduateStudents(GraduateStudentsRequest req);
    int runScheduledBatchCompletion();

    List<Map<String, Object>> searchPersons(String q);
    Map<String, Object> getPersonTimeline(Long personId);

    List<Map<String, Object>> listCollegeEvents();
    Map<String, Object> createCollegeEvent(CreateCollegeEventRequest req);
    Map<String, Object> getAttendance(Long eventId);
    Map<String, Object> markAttendance(Long eventId, List<AttendanceMarkItem> marks);
    Map<String, Object> markAttendanceByMaaId(Long eventId, String maaId);

    Map<String, Object> getVolunteeringAdmin();
    Map<String, Object> createVolunteerOpportunity(CreateVolunteerOpportunityRequest req);
    Map<String, Object> reviewVolunteerActivity(Long activityId, String decision, String reason);
}
