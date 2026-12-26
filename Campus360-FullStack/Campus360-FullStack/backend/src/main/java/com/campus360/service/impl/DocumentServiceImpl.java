package com.campus360.service.impl;

import com.campus360.dto.PageResponse;
import com.campus360.entity.Application;
import com.campus360.entity.Document;
import com.campus360.entity.Person;
import com.campus360.entity.User;
import com.campus360.exception.*;
import com.campus360.mapper.DomainMapper;
import com.campus360.repository.ApplicationRepository;
import com.campus360.repository.DocumentRepository;
import com.campus360.repository.PersonRepository;
import com.campus360.repository.UserRepository;
import com.campus360.security.AuthenticatedPrincipal;
import com.campus360.service.DocumentService;
import com.campus360.service.DomainEventService;
import com.campus360.service.FileStorageService;
import com.campus360.util.DocxPreviewConverter;
import com.campus360.validation.ValidationUtils;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.nio.file.Path;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

@Service
public class DocumentServiceImpl implements DocumentService {

    private final DocumentRepository documentRepository;
    private final PersonRepository personRepository;
    private final ApplicationRepository applicationRepository;
    private final UserRepository userRepository;
    private final FileStorageService storageService;
    private final DocxPreviewConverter docxPreviewConverter;
    private final DomainEventService eventService;
    private final DomainMapper mapper;
    private final long maxAppBytes;
    private final long maxDocBytes;

    public DocumentServiceImpl(
        DocumentRepository documentRepository,
        PersonRepository personRepository,
        ApplicationRepository applicationRepository,
        UserRepository userRepository,
        FileStorageService storageService,
        DocxPreviewConverter docxPreviewConverter,
        DomainEventService eventService,
        DomainMapper mapper,
        @Value("${app.storage.max-application-file-bytes:5242880}") long maxAppBytes,
        @Value("${app.storage.max-document-file-bytes:10485760}") long maxDocBytes
    ) {
        this.documentRepository = documentRepository;
        this.personRepository = personRepository;
        this.applicationRepository = applicationRepository;
        this.userRepository = userRepository;
        this.storageService = storageService;
        this.docxPreviewConverter = docxPreviewConverter;
        this.eventService = eventService;
        this.mapper = mapper;
        this.maxAppBytes = maxAppBytes;
        this.maxDocBytes = maxDocBytes;
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<Map<String, Object>> listDocuments(String uploadStatus, String search, int page, int pageSize) {
        int safePage = Math.max(1, page);
        int safeSize = Math.min(100, Math.max(1, pageSize));
        Page<Document> res = documentRepository.search(uploadStatus, search, PageRequest.of(safePage - 1, safeSize));
        return new PageResponse<>(
            res.getContent().stream().map(mapper::toDocumentMap).toList(),
            res.getTotalElements(),
            safePage,
            safeSize
        );
    }

    @Override
    public Map<String, Object> checkUpload(String fileName, String contentType, Long fileSize) {
        if (contentType == null || !ValidationUtils.matchesAllowedExtensionAndMime(fileName, contentType, false)) {
            throw new ApiException(HttpStatus.UNSUPPORTED_MEDIA_TYPE,
                "File type " + (contentType == null ? "unknown" : contentType) + " is not allowed (PDF, DOCX, DOC, JPG, PNG, GIF, WEBP, TXT, CSV)");
        }
        if (fileSize == null || fileSize <= 0 || fileSize > maxDocBytes) {
            throw new ApiException(HttpStatus.PAYLOAD_TOO_LARGE, "File is larger than " + (maxDocBytes / (1024 * 1024)) + " MB");
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("allowed", true);
        out.put("file_name", fileName);
        out.put("content_type", contentType);
        out.put("file_size", fileSize);
        out.put("upload_endpoint", "/documents/upload");
        out.put("expires_in", 300);
        return out;
    }

    @Override
    @Transactional
    public Map<String, Object> uploadDocument(MultipartFile file, Long applicationId, String docType, String label, AuthenticatedPrincipal principal) {
        validateMultipart(file, false, maxDocBytes);
        Person owner = null;
        Application app = null;
        if (applicationId != null) {
            app = applicationRepository.findDetailedById(applicationId)
                .orElseThrow(() -> new ResourceNotFoundException("Application not found"));
            owner = app.getPerson();
        } else if (principal.getUserId() != null) {
            owner = userRepository.findById(principal.getUserId()).map(User::getPerson).orElse(null);
        } else {
            owner = personRepository.findByEmailIgnoreCase(principal.getEmail()).orElse(null);
        }
        if (!principal.isStaff() && app != null && (owner == null || !owner.getEmail().equalsIgnoreCase(principal.getEmail()))) {
            throw new ForbiddenException("You cannot upload documents to another user's application");
        }

        String folder = app != null ? "applications/" + app.getId() : "documents";
        FileStorageService.StoredFile stored = storageService.store(file, folder);

        Document doc = new Document();
        doc.setPerson(owner);
        doc.setApplication(app);
        doc.setDocType(docType != null && !docType.isBlank() ? docType.trim() : null);
        doc.setLabel(label != null && !label.isBlank() ? label.trim() : stored.sanitizedName());
        doc.setFileName(stored.sanitizedName());
        doc.setContentType(normalizeContentType(file));
        doc.setFileSize(stored.fileSize());
        doc.setStorageKey(stored.storageKey());
        doc.setSha256Checksum(stored.sha256Checksum());
        doc.setUploadStatus("UPLOADED");
        doc.setReviewStatus("PENDING_REVIEW");
        doc.setUploadedAt(Instant.now());
        doc = documentRepository.save(doc);

        eventService.emit("document", doc.getId(), "DOCUMENT_UPLOADED", Map.of(
            "file_name", doc.getFileName(),
            "content_type", doc.getContentType(),
            "file_size", doc.getFileSize()
        ));
        return mapper.toDocumentMap(doc);
    }

    @Override
    @Transactional
    public Map<String, Object> uploadApplicationDocument(MultipartFile file, Long applicationId, String docType, String label, String verifiedEmail) {
        if (docType == null || !ValidationUtils.REQUIRED_APPLICATION_DOC_TYPES.contains(docType)) {
            throw new BusinessRuleException("Invalid required document type: " + docType);
        }
        validateMultipart(file, true, maxAppBytes);
        String contentType = normalizeContentType(file);
        if ("student_photo".equals(docType) && !("image/jpeg".equals(contentType) || "image/png".equals(contentType))) {
            throw new BusinessRuleException("Student photo must be JPG or PNG");
        }
        Application app = applicationRepository.findDetailedById(applicationId)
            .orElseThrow(() -> new ResourceNotFoundException("Application not found"));
        if (!app.getPerson().getEmail().equalsIgnoreCase(verifiedEmail)) {
            throw new ForbiddenException("You can only upload documents for your own application");
        }
        FileStorageService.StoredFile stored = storageService.store(file, "applications/" + app.getId());

        Document doc = documentRepository.findByApplicationIdAndDocType(app.getId(), docType).orElseGet(Document::new);
        String oldKey = doc.getStorageKey();
        doc.setPerson(app.getPerson());
        doc.setApplication(app);
        doc.setDocType(docType);
        doc.setLabel(label != null && !label.isBlank() ? label.trim() : docType);
        doc.setFileName(stored.sanitizedName());
        doc.setContentType(contentType);
        doc.setFileSize(stored.fileSize());
        doc.setStorageKey(stored.storageKey());
        doc.setSha256Checksum(stored.sha256Checksum());
        doc.setUploadStatus("UPLOADED");
        doc.setReviewStatus("PENDING_REVIEW");
        doc.setReviewReason(null);
        doc.setUploadedAt(Instant.now());
        doc = documentRepository.save(doc);
        if (oldKey != null && !oldKey.equals(stored.storageKey())) {
            storageService.deleteIfExists(oldKey);
        }
        return mapper.toDocumentMap(doc);
    }

    @Override
    @Transactional
    public Map<String, Object> uploadVolunteerDocument(MultipartFile file, String verifiedEmail) {
        validateMultipart(file, true, maxAppBytes);
        Person person = personRepository.findByEmailIgnoreCase(verifiedEmail)
            .orElseThrow(() -> new ResourceNotFoundException("Account not found"));
        FileStorageService.StoredFile stored = storageService.store(file, "volunteering/" + person.getId());
        Document doc = new Document();
        doc.setPerson(person);
        doc.setDocType("volunteer_evidence");
        doc.setLabel("Volunteering Evidence");
        doc.setFileName(stored.sanitizedName());
        doc.setContentType(normalizeContentType(file));
        doc.setFileSize(stored.fileSize());
        doc.setStorageKey(stored.storageKey());
        doc.setSha256Checksum(stored.sha256Checksum());
        doc.setUploadStatus("UPLOADED");
        doc.setReviewStatus("PENDING_REVIEW");
        doc.setUploadedAt(Instant.now());
        return mapper.toDocumentMap(documentRepository.save(doc));
    }

    @Override
    @Transactional(readOnly = true)
    public DocumentBinary loadForAccess(Long documentId, AuthenticatedPrincipal principal) {
        Document doc = getAuthorizedDocument(documentId, principal);
        Resource res = storageService.loadAsResource(doc.getStorageKey());
        return new DocumentBinary(doc, res);
    }

    @Override
    @Transactional(readOnly = true)
    public String renderDocxPreviewHtml(Long documentId, AuthenticatedPrincipal principal) {
        Document doc = getAuthorizedDocument(documentId, principal);
        String ext = ValidationUtils.extractExtension(doc.getFileName());
        if (!"docx".equals(ext) && !"application/vnd.openxmlformats-officedocument.wordprocessingml.document".equalsIgnoreCase(doc.getContentType())) {
            throw new BusinessRuleException("HTML inline conversion is only supported for DOCX files");
        }
        Path path = storageService.resolvePath(doc.getStorageKey());
        return docxPreviewConverter.convertToSafeHtml(path, doc.getFileName());
    }

    @Override
    @Transactional
    public void deleteDocument(Long documentId, AuthenticatedPrincipal principal) {
        Document doc = getAuthorizedDocument(documentId, principal);
        if (!principal.isStaff()) {
            throw new ForbiddenException("Only administrators can delete documents");
        }
        String key = doc.getStorageKey();
        documentRepository.delete(doc);
        storageService.deleteIfExists(key);
        eventService.emit("document", documentId, "DOCUMENT_DELETED", Map.of("file_name", doc.getFileName()));
    }

    private Document getAuthorizedDocument(Long documentId, AuthenticatedPrincipal principal) {
        Document doc = documentRepository.findById(documentId)
            .orElseThrow(() -> new ResourceNotFoundException("Document not found"));
        if (principal.isStaff()) return doc;
        String ownerEmail = doc.getPerson() != null ? doc.getPerson().getEmail() : null;
        if (ownerEmail == null || !ownerEmail.equalsIgnoreCase(principal.getEmail())) {
            throw new ForbiddenException("You do not have permission to access this document");
        }
        return doc;
    }

    private void validateMultipart(MultipartFile file, boolean strictApplicationMode, long maxBytes) {
        if (file == null || file.isEmpty()) {
            throw new BusinessRuleException("Please choose a file to upload");
        }
        if (file.getSize() > maxBytes) {
            throw new ApiException(HttpStatus.PAYLOAD_TOO_LARGE, "File is larger than " + (maxBytes / (1024 * 1024)) + " MB");
        }
        String fileName = file.getOriginalFilename();
        String contentType = normalizeContentType(file);
        if (!ValidationUtils.matchesAllowedExtensionAndMime(fileName, contentType, strictApplicationMode)) {
            String allowed = strictApplicationMode ? "PDF, JPG, PNG" : "PDF, DOCX, DOC, JPG, PNG, GIF, WEBP, TXT, CSV";
            throw new ApiException(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "Unsupported file type or mismatched extension. Allowed: " + allowed);
        }
        ValidationUtils.verifyMagicBytes(file, contentType);
    }

    private String normalizeContentType(MultipartFile file) {
        String ct = file.getContentType();
        if (ct == null || ct.isBlank()) {
            String ext = ValidationUtils.extractExtension(file.getOriginalFilename());
            return switch (ext) {
                case "pdf" -> "application/pdf";
                case "jpg", "jpeg" -> "image/jpeg";
                case "png" -> "image/png";
                case "gif" -> "image/gif";
                case "webp" -> "image/webp";
                case "docx" -> "application/vnd.openxmlformats-officedocument.wordprocessingml.document";
                case "doc" -> "application/msword";
                case "txt" -> "text/plain";
                case "csv" -> "text/csv";
                default -> "application/octet-stream";
            };
        }
        return ct.toLowerCase().trim();
    }
}
