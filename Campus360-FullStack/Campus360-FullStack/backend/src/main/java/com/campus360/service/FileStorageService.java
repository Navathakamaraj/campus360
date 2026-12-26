package com.campus360.service;

import org.springframework.core.io.Resource;
import org.springframework.web.multipart.MultipartFile;
import java.nio.file.Path;

public interface FileStorageService {
    record StoredFile(String storageKey, String sha256Checksum, long fileSize, String sanitizedName) {}

    StoredFile store(MultipartFile file, String folder);
    Resource loadAsResource(String storageKey);
    Path resolvePath(String storageKey);
    void deleteIfExists(String storageKey);
}
