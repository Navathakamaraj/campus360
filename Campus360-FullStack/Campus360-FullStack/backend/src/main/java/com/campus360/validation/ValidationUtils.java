package com.campus360.validation;

import com.campus360.exception.BusinessRuleException;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

public final class ValidationUtils {

    private static final Pattern EMAIL_PATTERN = Pattern.compile("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$");
    private static final Pattern PHONE_PATTERN = Pattern.compile("^[6-9]\\d{9}$");
    private static final Pattern MAA_ID_PATTERN = Pattern.compile("^MAA\\d{7,12}$");
    private static final Pattern UNSAFE_CHARS = Pattern.compile("[<>\\u0000-\\u001f]");

    public static final Set<String> APPLICATION_ALLOWED_MIMES = Set.of(
        "application/pdf", "image/jpeg", "image/png"
    );

    public static final Map<String, Set<String>> DOCUMENT_ALLOWED_MIME_EXTENSIONS = Map.ofEntries(
        Map.entry("application/pdf", Set.of("pdf")),
        Map.entry("image/jpeg", Set.of("jpg", "jpeg")),
        Map.entry("image/png", Set.of("png")),
        Map.entry("image/gif", Set.of("gif")),
        Map.entry("image/webp", Set.of("webp")),
        Map.entry("application/vnd.openxmlformats-officedocument.wordprocessingml.document", Set.of("docx")),
        Map.entry("application/msword", Set.of("doc")),
        Map.entry("text/plain", Set.of("txt")),
        Map.entry("text/csv", Set.of("csv"))
    );

    public static final List<String> REQUIRED_APPLICATION_DOC_TYPES = List.of(
        "aadhaar", "income_certificate", "marksheet_10", "marksheet_12", "student_photo"
    );

    private ValidationUtils() {}

    public static String normalizeEmail(String email) {
        if (email == null) return "";
        return email.trim().toLowerCase(Locale.ROOT);
    }

    public static boolean isValidEmail(String email) {
        return email != null && EMAIL_PATTERN.matcher(normalizeEmail(email)).matches();
    }

    public static boolean isValidPhone(String phone) {
        return phone != null && PHONE_PATTERN.matcher(phone.trim()).matches();
    }

    public static boolean isValidMaaId(String maaId) {
        return maaId != null && MAA_ID_PATTERN.matcher(maaId.trim().toUpperCase(Locale.ROOT)).matches();
    }

    public static boolean isValidText(String value, int min, int max) {
        if (value == null) return false;
        String trimmed = value.trim();
        return trimmed.length() >= min && trimmed.length() <= max && !UNSAFE_CHARS.matcher(value).find();
    }

    public static LocalDate parseDateOrNull(String value) {
        if (value == null || !value.matches("^\\d{4}-\\d{2}-\\d{2}$")) return null;
        try {
            return LocalDate.parse(value);
        } catch (Exception e) {
            return null;
        }
    }

    public static String extractExtension(String fileName) {
        if (fileName == null) return "";
        int dot = fileName.lastIndexOf('.');
        if (dot < 0 || dot == fileName.length() - 1) return "";
        return fileName.substring(dot + 1).toLowerCase(Locale.ROOT);
    }

    public static String sanitizeFilename(String fileName) {
        if (fileName == null || fileName.isBlank()) return "document";
        String base = fileName.replace("\\", "/");
        int slash = base.lastIndexOf('/');
        if (slash >= 0) base = base.substring(slash + 1);
        base = base.replaceAll("[^a-zA-Z0-9._()\\- ]", "_").trim();
        if (base.isEmpty()) return "document";
        return base.length() > 150 ? base.substring(base.length() - 150) : base;
    }

    public static boolean matchesAllowedExtensionAndMime(String fileName, String contentType, boolean strictApplicationMode) {
        if (!isValidText(fileName, 1, 200) || contentType == null) return false;
        String mime = contentType.toLowerCase(Locale.ROOT).trim();
        String ext = extractExtension(fileName);
        if (strictApplicationMode && !APPLICATION_ALLOWED_MIMES.contains(mime)) {
            return false;
        }
        Set<String> allowedExts = DOCUMENT_ALLOWED_MIME_EXTENSIONS.get(mime);
        return allowedExts != null && allowedExts.contains(ext);
    }

    public static void verifyMagicBytes(MultipartFile file, String contentType) {
        String mime = contentType.toLowerCase(Locale.ROOT).trim();
        try (InputStream is = file.getInputStream()) {
            byte[] header = is.readNBytes(12);
            if (header.length < 4) {
                if ("text/plain".equals(mime) || "text/csv".equals(mime)) return;
                throw new BusinessRuleException("Uploaded file appears to be empty or corrupted");
            }
            boolean valid = switch (mime) {
                case "application/pdf" -> header[0] == '%' && header[1] == 'P' && header[2] == 'D' && header[3] == 'F';
                case "image/png" -> (header[0] & 0xFF) == 0x89 && header[1] == 'P' && header[2] == 'N' && header[3] == 'G';
                case "image/jpeg" -> (header[0] & 0xFF) == 0xFF && (header[1] & 0xFF) == 0xD8 && (header[2] & 0xFF) == 0xFF;
                case "image/gif" -> header[0] == 'G' && header[1] == 'I' && header[2] == 'F';
                case "image/webp" -> header.length >= 12
                    && header[0] == 'R' && header[1] == 'I' && header[2] == 'F' && header[3] == 'F'
                    && header[8] == 'W' && header[9] == 'E' && header[10] == 'B' && header[11] == 'P';
                case "application/vnd.openxmlformats-officedocument.wordprocessingml.document" ->
                    header[0] == 'P' && header[1] == 'K' && (header[2] == 3 || header[2] == 5 || header[2] == 7);
                case "application/msword" ->
                    (header[0] & 0xFF) == 0xD0 && (header[1] & 0xFF) == 0xCF && (header[2] & 0xFF) == 0x11 && (header[3] & 0xFF) == 0xE0;
                case "text/plain", "text/csv" -> true;
                default -> false;
            };
            if (!valid) {
                throw new BusinessRuleException("File contents do not match the declared file type (" + mime + ")");
            }
        } catch (IOException e) {
            throw new BusinessRuleException("Unable to read uploaded file contents");
        }
    }
}
