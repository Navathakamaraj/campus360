package com.campus360.service;

import com.campus360.dto.DomainDtos.*;
import com.campus360.dto.PageResponse;
import java.util.List;
import java.util.Map;

public interface AdmissionsService {
    Map<String, Object> getDashboard();
    List<Map<String, Object>> listCycles();
    Map<String, Object> createCycle(CreateCycleRequest req);
    Map<String, Object> updateCycleStatus(Long id, String status);
    List<Map<String, Object>> compareCycles();

    PageResponse<Map<String, Object>> listApplications(Long cycleId, String status, String district, String search, int page, int pageSize);
    List<Long> listApplicationIds(Long cycleId, String status, String district, String search);
    Map<String, Object> getApplication(Long id);
    Map<String, Object> bulkUpdateStatus(BulkStatusRequest req);
    Map<String, Object> importStatus(ImportStatusRequest req);
    Map<String, Object> listRejected(Long cycleId, String search, int page, int pageSize);
    Map<String, Object> reviewDocument(Long applicationId, Long documentId, String decision, String reason);
}
