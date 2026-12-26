package com.campus360.service;

import com.campus360.dto.PageResponse;
import com.campus360.entity.Document;
import com.campus360.security.AuthenticatedPrincipal;
import org.springframework.core.io.Resource;
import org.springframework.web.multipart.MultipartFile;
import java.util.Map;

public interface DocumentService {
    record DocumentBinary(Document document, Resource resource) {}

    PageResponse<Map<String, Object>> listDocuments(String uploadStatus, String search, int page, int pageSize);
    Map<String, Object> checkUpload(String fileName, String contentType, Long fileSize);
    Map<String, Object> uploadDocument(MultipartFile file, Long applicationId, String docType, String label, AuthenticatedPrincipal principal);
    Map<String, Object> uploadApplicationDocument(MultipartFile file, Long applicationId, String docType, String label, String verifiedEmail);
    Map<String, Object> uploadVolunteerDocument(MultipartFile file, String verifiedEmail);
    DocumentBinary loadForAccess(Long documentId, AuthenticatedPrincipal principal);
    String renderDocxPreviewHtml(Long documentId, AuthenticatedPrincipal principal);
    void deleteDocument(Long documentId, AuthenticatedPrincipal principal);
}
