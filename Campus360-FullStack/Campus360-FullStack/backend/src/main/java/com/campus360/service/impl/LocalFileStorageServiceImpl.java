package com.campus360.service.impl;

import com.campus360.exception.FileStorageException;
import com.campus360.service.FileStorageService;
import com.campus360.validation.ValidationUtils;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.*;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.UUID;

@Service
public class LocalFileStorageServiceImpl implements FileStorageService {

    private final Path rootLocation;

    public LocalFileStorageServiceImpl(@Value("${app.storage.root:./data/uploads}") String storageRoot) {
        this.rootLocation = Paths.get(storageRoot).toAbsolutePath().normalize();
        try {
            Files.createDirectories(this.rootLocation);
        } catch (IOException ex) {
            throw new FileStorageException(HttpStatus.INTERNAL_SERVER_ERROR, "Could not initialize file storage directory", ex);
        }
    }

    @Override
    public StoredFile store(MultipartFile file, String folder) {
        if (file == null || file.isEmpty()) {
            throw new FileStorageException(HttpStatus.UNPROCESSABLE_ENTITY, "Uploaded file is empty");
        }
        String sanitizedName = ValidationUtils.sanitizeFilename(file.getOriginalFilename());
        String ext = ValidationUtils.extractExtension(sanitizedName);
        String safeFolder = (folder == null || folder.isBlank()) ? "general" : folder.replaceAll("[^a-zA-Z0-9/_-]", "");
        String uniqueName = UUID.randomUUID() + (ext.isEmpty() ? "" : "." + ext);
        String storageKey = safeFolder.replaceAll("^/+|/+$", "") + "/" + uniqueName;
        Path target = resolvePath(storageKey);
        try {
            Files.createDirectories(target.getParent());
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            try (InputStream is = file.getInputStream()) {
                byte[] buffer = new byte[8192];
                int read;
                try (var out = Files.newOutputStream(target, StandardOpenOption.CREATE_NEW)) {
                    while ((read = is.read(buffer)) != -1) {
                        out.write(buffer, 0, read);
                        digest.update(buffer, 0, read);
                    }
                }
            }
            String checksum = HexFormat.of().formatHex(digest.digest());
            return new StoredFile(storageKey, checksum, file.getSize(), sanitizedName);
        } catch (Exception ex) {
            deleteIfExists(storageKey);
            throw new FileStorageException(HttpStatus.INTERNAL_SERVER_ERROR, "Failed to store uploaded file securely", ex);
        }
    }

    @Override
    public Resource loadAsResource(String storageKey) {
        try {
            Path file = resolvePath(storageKey);
            Resource resource = new UrlResource(file.toUri());
            if (resource.exists() && resource.isReadable()) {
                return resource;
            }
            throw new FileStorageException(HttpStatus.NOT_FOUND, "Stored file binary is unavailable");
        } catch (FileStorageException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new FileStorageException(HttpStatus.INTERNAL_SERVER_ERROR, "Failed to read stored file", ex);
        }
    }

    @Override
    public Path resolvePath(String storageKey) {
        if (storageKey == null || storageKey.isBlank()) {
            throw new FileStorageException(HttpStatus.BAD_REQUEST, "Invalid storage key");
        }
        Path resolved = rootLocation.resolve(storageKey).normalize().toAbsolutePath();
        if (!resolved.startsWith(rootLocation)) {
            throw new FileStorageException(HttpStatus.FORBIDDEN, "Path traversal attempt rejected");
        }
        return resolved;
    }

    @Override
    public void deleteIfExists(String storageKey) {
        try {
            Files.deleteIfExists(resolvePath(storageKey));
        } catch (Exception ignored) {
            // Best effort cleanup
        }
    }
}
