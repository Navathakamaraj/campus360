package com.campus360.controller;

import com.campus360.dto.DomainDtos.PresignUploadRequest;
import com.campus360.dto.PageResponse;
import com.campus360.security.AuthenticatedPrincipal;
import com.campus360.security.SecurityUtils;
import com.campus360.service.DocumentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.nio.charset.StandardCharsets;
import java.util.Map;

@RestController
@Tag(name = "Documents & Preview", description = "Secure document upload, search, inline PDF/image/DOCX preview, and download")
public class DocumentController {

    private final DocumentService documentService;

    public DocumentController(DocumentService documentService) {
        this.documentService = documentService;
    }

    @GetMapping("/admin/documents")
    public PageResponse<Map<String, Object>> listDocuments(
        @RequestParam(name = "upload_status", required = false) String uploadStatus,
        @RequestParam(required = false) String search,
        @RequestParam(defaultValue = "1") int page,
        @RequestParam(defaultValue = "20") int pageSize
    ) {
        return documentService.listDocuments(uploadStatus, search, page, pageSize);
    }

    @PostMapping("/uploads/presign")
    @Operation(summary = "Validate file metadata before upload")
    public Map<String, Object> presign(@RequestBody PresignUploadRequest req) {
        return documentService.checkUpload(req.file_name(), req.content_type(), req.file_size());
    }

    @PostMapping(value = "/documents/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "Upload a document (PDF, DOCX, DOC, JPG, PNG, GIF, WEBP, TXT, CSV)")
    public ResponseEntity<Map<String, Object>> upload(
        @RequestParam("file") MultipartFile file,
        @RequestParam(value = "application_id", required = false) Long applicationId,
        @RequestParam(value = "doc_type", required = false) String docType,
        @RequestParam(value = "label", required = false) String label
    ) {
        AuthenticatedPrincipal principal = SecurityUtils.requireAuthenticated();
        return ResponseEntity.status(HttpStatus.CREATED)
            .body(documentService.uploadDocument(file, applicationId, docType, label, principal));
    }

    @GetMapping("/documents/{id}/preview")
    @Operation(summary = "Stream document inline for in-app preview (PDF, images, text)")
    public ResponseEntity<Resource> preview(@PathVariable Long id) {
        AuthenticatedPrincipal principal = SecurityUtils.requireAuthenticated();
        DocumentService.DocumentBinary binary = documentService.loadForAccess(id, principal);
        ContentDisposition disposition = ContentDisposition.inline()
            .filename(binary.document().getFileName(), StandardCharsets.UTF_8)
            .build();
        return ResponseEntity.ok()
            .contentType(parseMediaType(binary.document().getContentType()))
            .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
            .header("X-Content-Type-Options", "nosniff")
            .contentLength(binary.document().getFileSize())
            .body(binary.resource());
    }

    @GetMapping(value = "/documents/{id}/preview-html", produces = MediaType.TEXT_HTML_VALUE)
    @Operation(summary = "Render DOCX document as safe HTML for inline in-app preview")
    public ResponseEntity<String> previewHtml(@PathVariable Long id) {
        AuthenticatedPrincipal principal = SecurityUtils.requireAuthenticated();
        String html = documentService.renderDocxPreviewHtml(id, principal);
        return ResponseEntity.ok()
            .contentType(new MediaType("text", "html", StandardCharsets.UTF_8))
            .header("X-Content-Type-Options", "nosniff")
            .header("Content-Security-Policy", "default-src 'none'; style-src 'unsafe-inline'")
            .body(html);
    }

    @GetMapping("/documents/{id}/download")
    @Operation(summary = "Download document as attachment")
    public ResponseEntity<Resource> download(@PathVariable Long id) {
        AuthenticatedPrincipal principal = SecurityUtils.requireAuthenticated();
        DocumentService.DocumentBinary binary = documentService.loadForAccess(id, principal);
        ContentDisposition disposition = ContentDisposition.attachment()
            .filename(binary.document().getFileName(), StandardCharsets.UTF_8)
            .build();
        return ResponseEntity.ok()
            .contentType(parseMediaType(binary.document().getContentType()))
            .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
            .header("X-Content-Type-Options", "nosniff")
            .contentLength(binary.document().getFileSize())
            .body(binary.resource());
    }

    @DeleteMapping("/documents/{id}")
    @Operation(summary = "Delete a document record and stored binary (admin only)")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        AuthenticatedPrincipal principal = SecurityUtils.requireAuthenticated();
        documentService.deleteDocument(id, principal);
        return ResponseEntity.noContent().build();
    }

    private MediaType parseMediaType(String contentType) {
        try {
            return MediaType.parseMediaType(contentType);
        } catch (Exception e) {
            return MediaType.APPLICATION_OCTET_STREAM;
        }
    }
}
