package com.campus360.service;

import com.campus360.dto.DomainDtos.*;
import java.util.List;
import java.util.Map;

public interface AlumniService {
    List<Map<String, Object>> listAlumniRegistrations(String registrationStatus);
    Map<String, Object> reviewAlumniRegistration(Long id, String decision, String reason);
    List<Map<String, Object>> listAlumni(String search, String company, Integer graduationYear);
    Map<String, Object> getAlumni(Long id);
    List<Map<String, Object>> listStudentsForAlumni(String q);
    Map<String, Object> addAlumniFromStudent(AddAlumniRequest req);
    Map<String, Object> addCareerEntry(Long alumniId, AddCareerRequest req);
    List<Map<String, Object>> listCompanies();
    Map<String, Object> mergeCompanies(String normalizedName);
    String normalizePreview(String name);
}
