package com.campus360.service;

import java.util.List;
import java.util.Map;

public interface PortalService {
    Map<String, Object> applicantLookup(String verifiedEmail);
    Map<String, Object> submitApplication(String verifiedEmail, Map<String, Object> payload);
    Map<String, Object> updateStudentProfile(String verifiedEmail, Map<String, Object> profile);
    Map<String, Object> updateAlumniCareerStatus(String verifiedEmail, Map<String, Object> career);
    Map<String, Object> updateStudentVolunteering(String verifiedEmail, String details);
    List<Map<String, Object>> listStudentVolunteerOpportunities(String verifiedEmail);
    Map<String, Object> joinVolunteerOpportunity(String verifiedEmail, Long opportunityId);
    List<Map<String, Object>> listStudentVolunteerActivities(String verifiedEmail);
    Map<String, Object> addStudentVolunteerActivity(String verifiedEmail, Map<String, Object> activity);
}
