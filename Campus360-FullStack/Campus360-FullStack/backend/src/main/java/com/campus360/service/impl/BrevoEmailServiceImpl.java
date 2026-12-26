package com.campus360.service.impl;

import com.campus360.entity.Application;
import com.campus360.entity.EmailNotificationLog;
import com.campus360.exception.ApiException;
import com.campus360.repository.EmailNotificationLogRepository;
import com.campus360.service.EmailService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class BrevoEmailServiceImpl implements EmailService {

    private static final Logger log = LoggerFactory.getLogger(BrevoEmailServiceImpl.class);
    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("dd MMM yyyy, hh:mm a z").withZone(ZoneId.of("Asia/Kolkata"));
    private static final String DEFAULT_BREVO_API_URL = "https://api.brevo.com/v3/smtp/email";

    private final EmailNotificationLogRepository notificationLogRepository;
    private final ObjectMapper objectMapper;
    private final HttpClient httpClient;
    private final boolean mailEnabled;
    private final String provider;
    private final String fromAddress;
    private final String fromName;
    private final String replyTo;
    private final String brevoApiKey;
    private final String brevoApiUrl;

    public BrevoEmailServiceImpl(
        EmailNotificationLogRepository notificationLogRepository,
        ObjectMapper objectMapper,
        @Value("${maatram.email.enabled:true}") boolean mailEnabled,
        @Value("${maatram.email.provider:brevo}") String provider,
        @Value("${maatram.email.from-address:}") String fromAddress,
        @Value("${maatram.email.from-name:Maatram Foundation}") String fromName,
        @Value("${maatram.email.reply-to:}") String replyTo,
        @Value("${maatram.email.brevo.api-key:}") String brevoApiKey,
        @Value("${maatram.email.brevo.api-url:" + DEFAULT_BREVO_API_URL + "}") String brevoApiUrl
    ) {
        this.notificationLogRepository = notificationLogRepository;
        this.objectMapper = objectMapper;
        this.httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .build();
        this.mailEnabled = mailEnabled;
        this.provider = provider != null ? provider.trim() : "";
        this.fromAddress = fromAddress != null ? fromAddress.trim() : "";
        this.fromName = fromName != null ? fromName.trim() : "";
        this.replyTo = replyTo != null ? replyTo.trim() : "";
        this.brevoApiKey = brevoApiKey != null ? brevoApiKey.trim() : "";
        this.brevoApiUrl = (brevoApiUrl != null && !brevoApiUrl.isBlank()) ? brevoApiUrl.trim() : DEFAULT_BREVO_API_URL;
    }

    @Override
    public void sendOtpEmail(String recipientEmail, String otpCode, int ttlMinutes) {
        ensureBrevoConfigured();
        String subject = "Your Campus360 Verification Code";
        String html = buildEmailTemplate(
            "#1d4ed8",
            "Verify your email address",
            "<p>Use the one-time verification code below to access your Campus360 portal:</p>"
                + "<div style=\"font-size:28px;font-weight:700;letter-spacing:6px;padding:16px;margin:16px 0;background:#f3f4f6;border-radius:8px;text-align:center;color:#111827;\">"
                + escape(otpCode) + "</div>"
                + "<p>This code expires in <strong>" + ttlMinutes + " minutes</strong>. Do not share it with anyone.</p>"
        );
        String plain = "Your Campus360 verification code is: " + otpCode + "\nValid for " + ttlMinutes + " minutes.";
        try {
            deliverViaBrevo(recipientEmail, subject, plain, html);
            log.info("OTP verification email sent via Brevo to {}", recipientEmail);
        } catch (Exception ex) {
            log.error("Failed to send OTP email via Brevo to {}: {}", recipientEmail, ex.getMessage());
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "Unable to send verification email right now. Please check Brevo email configuration.");
        }
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void sendApplicationConfirmation(Application application) {
        String idempotencyKey = "APP_SUBMITTED:" + application.getId();
        if (notificationLogRepository.existsByIdempotencyKeyAndStatus(idempotencyKey, "SENT")) {
            log.debug("Skipping duplicate confirmation email for {}", idempotencyKey);
            return;
        }
        String recipient = application.getPerson().getEmail();
        String applicantName = application.getPerson().getFullName();
        String cycleName = application.getCycle().getCycleName();
        String course = application.getPreferredCourse() != null ? application.getPreferredCourse() : "-";
        String submittedAt = application.getSubmittedAt() != null ? FMT.format(application.getSubmittedAt()) : FMT.format(Instant.now());
        String subject = "Application Received — " + application.getApplicationNumber() + " (Campus360)";

        String bodyHtml = "<p>Dear <strong>" + escape(applicantName) + "</strong>,</p>"
            + "<p>Thank you for submitting your application to Campus360. We have received your submission successfully.</p>"
            + "<table style=\"width:100%;border-collapse:collapse;margin:16px 0;font-size:14px;\">"
            + row("Application Reference", "<strong>" + escape(application.getApplicationNumber()) + "</strong>")
            + row("Admission Cycle", escape(cycleName))
            + row("Preferred Course", escape(course))
            + row("Current Status", "SUBMITTED")
            + row("Submitted At", escape(submittedAt))
            + "</table>"
            + "<p>Please keep your application reference number safe. You can track your status and document verification progress anytime in the Campus360 portal.</p>";

        String plain = "Dear " + applicantName + ",\n\n"
            + "Your Campus360 application has been received.\n"
            + "Application Reference: " + application.getApplicationNumber() + "\n"
            + "Cycle: " + cycleName + "\n"
            + "Preferred Course: " + course + "\n"
            + "Status: SUBMITTED\n"
            + "Submitted At: " + submittedAt + "\n";

        sendIdempotent(idempotencyKey, recipient, "APPLICATION_CONFIRMATION", subject, plain,
            buildEmailTemplate("#1d4ed8", "Application Confirmation", bodyHtml), "application", application.getId());
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public boolean sendApplicationStatusUpdate(StatusUpdateEmail n) {
        String status = n.toStatus() != null ? n.toStatus().trim().toUpperCase() : "UPDATED";
        String idempotencyKey = "APP_STATUS:" + n.applicationId() + ":" + status + ":" + (n.eventUuid() != null ? n.eventUuid() : "manual");
        if (notificationLogRepository.existsByIdempotencyKeyAndStatus(idempotencyKey, "SENT")) {
            return true;
        }

        String recipient = n.recipientEmail() != null ? n.recipientEmail().trim() : "";
        String applicantName = (n.applicantName() != null && !n.applicantName().isBlank()) ? n.applicantName().trim() : "Applicant";
        String reason = n.reason() != null ? n.reason().trim() : "";
        String updatedAt = FMT.format(Instant.now());

        StatusCopy copy = statusCopyFor(status);
        String subject = copy.subjectPrefix() + " — " + n.applicationNumber() + " (Maatram Campus360)";

        StringBuilder rows = new StringBuilder();
        rows.append(row("Application Reference", "<strong>" + escape(n.applicationNumber()) + "</strong>"));
        if (n.cycleName() != null && !n.cycleName().isBlank()) {
            rows.append(row("Admission Cycle", escape(n.cycleName())));
        }
        rows.append(row("Updated Status", "<strong style=\"color:" + copy.accentColor() + ";\">" + escape(copy.label()) + "</strong>"));
        if ("SELECTED".equals(status)) {
            if (n.maaId() != null && !n.maaId().isBlank()) {
                rows.append(row("Maa ID", "<strong>" + escape(n.maaId()) + "</strong>"));
            }
            if (n.department() != null && !n.department().isBlank()) {
                rows.append(row("Department", escape(n.department())));
            }
        }
        rows.append(row("Updated On", escape(updatedAt)));

        String reasonBlockHtml = reason.isEmpty() ? "" :
            "<div style=\"margin:16px 0;padding:12px 14px;border-left:4px solid " + copy.accentColor()
                + ";background:#f9fafb;border-radius:4px;\">"
                + "<div style=\"font-size:12px;font-weight:600;color:#4b5563;text-transform:uppercase;letter-spacing:0.4px;margin-bottom:4px;\">Message from Admissions Team</div>"
                + "<div style=\"color:#111827;\">" + escape(reason) + "</div>"
                + "</div>";

        String bodyHtml = "<p>Dear <strong>" + escape(applicantName) + "</strong>,</p>"
            + "<p>" + escape(copy.intro()) + "</p>"
            + "<table style=\"width:100%;border-collapse:collapse;margin:16px 0;font-size:14px;\">"
            + rows
            + "</table>"
            + reasonBlockHtml
            + "<p>" + escape(copy.nextStep()) + "</p>";

        StringBuilder plain = new StringBuilder();
        plain.append("Dear ").append(applicantName).append(",\n\n");
        plain.append(copy.intro()).append("\n\n");
        plain.append("Application Reference: ").append(n.applicationNumber()).append("\n");
        if (n.cycleName() != null && !n.cycleName().isBlank()) {
            plain.append("Admission Cycle: ").append(n.cycleName()).append("\n");
        }
        plain.append("Updated Status: ").append(copy.label()).append("\n");
        if ("SELECTED".equals(status)) {
            if (n.maaId() != null && !n.maaId().isBlank()) {
                plain.append("Maa ID: ").append(n.maaId()).append("\n");
            }
            if (n.department() != null && !n.department().isBlank()) {
                plain.append("Department: ").append(n.department()).append("\n");
            }
        }
        plain.append("Updated On: ").append(updatedAt).append("\n");
        if (!reason.isEmpty()) {
            plain.append("\nMessage from Admissions Team:\n").append(reason).append("\n");
        }
        plain.append("\n").append(copy.nextStep()).append("\n");

        return sendIdempotent(
            idempotencyKey,
            recipient,
            "APPLICATION_STATUS_UPDATE",
            subject,
            plain.toString(),
            buildEmailTemplate(copy.accentColor(), copy.headerTitle(), bodyHtml),
            "application",
            n.applicationId()
        );
    }

    private record StatusCopy(String accentColor, String headerTitle, String subjectPrefix, String label, String intro, String nextStep) {}

    private StatusCopy statusCopyFor(String status) {
        return switch (status) {
            case "UNDER_REVIEW" -> new StatusCopy(
                "#1d4ed8",
                "Application Under Review",
                "Application Under Review",
                "Under Review",
                "Your application is now being reviewed by the Maatram admissions team.",
                "We will email you again as soon as there is an update. You can also sign in to the Campus360 portal anytime to check your application status."
            );
            case "SHORTLISTED" -> new StatusCopy(
                "#b45309",
                "Congratulations — You Are Shortlisted",
                "Application Shortlisted",
                "Shortlisted",
                "Congratulations! Your application has been shortlisted for the next stage of the Maatram selection process.",
                "Please keep an eye on your email and sign in to the Campus360 portal for further instructions and updates."
            );
            case "SELECTED" -> new StatusCopy(
                "#15803d",
                "Congratulations — You Are Selected",
                "Application Selected",
                "Selected",
                "Congratulations! We are delighted to inform you that you have been selected for the Maatram program.",
                "Please sign in to the Campus360 portal using your registered email address to view your student dashboard and Maa ID."
            );
            case "REJECTED" -> new StatusCopy(
                "#b91c1c",
                "Application Status Update",
                "Application Status Update",
                "Rejected",
                "Thank you for applying to the Maatram program. After careful review, we are unable to move forward with your application at this time.",
                "You may sign in to the Campus360 portal to view your application record. We wish you the very best in your future endeavors."
            );
            default -> {
                String readable = status.replace('_', ' ');
                yield new StatusCopy(
                    "#1d4ed8",
                    "Application Status Update",
                    "Application Status Update (" + readable + ")",
                    readable,
                    "The status of your Campus360 application has been updated.",
                    "Sign in to the Campus360 portal using your registered email address to view full details."
                );
            }
        };
    }

    private boolean sendIdempotent(String idempotencyKey, String recipient, String type, String subject,
                                   String plain, String html, String aggregateType, Long aggregateId) {
        EmailNotificationLog entry = notificationLogRepository.findByIdempotencyKey(idempotencyKey)
            .orElseGet(() -> {
                EmailNotificationLog created = new EmailNotificationLog();
                created.setIdempotencyKey(idempotencyKey);
                created.setRecipientEmail(recipient);
                created.setNotificationType(type);
                created.setSubject(subject);
                created.setAggregateType(aggregateType);
                created.setAggregateId(aggregateId);
                created.setStatus("PENDING");
                return created;
            });

        if (recipient == null || recipient.isBlank()) {
            entry.setStatus("FAILED");
            entry.setErrorMessage("Recipient email address is missing.");
            notificationLogRepository.save(entry);
            log.warn("Skipped sending {} email for {} #{}: recipient email missing", type, aggregateType, aggregateId);
            return false;
        }

        String configError = getConfigurationError();
        if (configError != null) {
            entry.setStatus("FAILED");
            entry.setErrorMessage(configError);
            notificationLogRepository.save(entry);
            log.warn("Skipped sending {} email to {}: {}", type, recipient, configError);
            return false;
        }

        try {
            deliverViaBrevo(recipient, subject, plain, html);
            entry.setStatus("SENT");
            entry.setErrorMessage(null);
            entry.setSentAt(Instant.now());
            notificationLogRepository.save(entry);
            log.info("Sent {} email ({}) via Brevo to {}", type, idempotencyKey, recipient);
            return true;
        } catch (Exception ex) {
            entry.setStatus("FAILED");
            entry.setErrorMessage(ex.getMessage());
            notificationLogRepository.save(entry);
            log.error("Failed to send {} email ({}) via Brevo to {}: {}", type, idempotencyKey, recipient, ex.getMessage());
            return false;
        }
    }

    private String getConfigurationError() {
        if (!mailEnabled) {
            return "Email delivery is disabled (set maatram.email.enabled=true).";
        }
        if (!"brevo".equalsIgnoreCase(provider)) {
            return "Unsupported email provider '" + provider + "'. Expected 'brevo'.";
        }
        if (fromAddress.isBlank()) {
            return "Brevo sender address is not configured (set maatram.email.from-address).";
        }
        if (brevoApiKey.isBlank()) {
            return "Brevo API key is not configured (set maatram.email.brevo.api-key / BREVO_API_KEY).";
        }
        return null;
    }

    private void ensureBrevoConfigured() {
        String error = getConfigurationError();
        if (error != null) {
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, error);
        }
    }

    private void deliverViaBrevo(String to, String subject, String plain, String html) throws Exception {
        Map<String, Object> sender = new LinkedHashMap<>();
        sender.put("email", fromAddress);
        if (!fromName.isBlank()) {
            sender.put("name", fromName);
        }

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("sender", sender);
        payload.put("to", List.of(Map.of("email", to)));
        if (!replyTo.isBlank()) {
            payload.put("replyTo", Map.of("email", replyTo));
        }
        payload.put("subject", subject);
        payload.put("textContent", plain);
        payload.put("htmlContent", html);

        String json = objectMapper.writeValueAsString(payload);
        HttpRequest request = HttpRequest.newBuilder()
            .uri(URI.create(brevoApiUrl))
            .timeout(Duration.ofSeconds(15))
            .header("api-key", brevoApiKey)
            .header("Content-Type", "application/json")
            .header("Accept", "application/json")
            .POST(HttpRequest.BodyPublishers.ofString(json, StandardCharsets.UTF_8))
            .build();

        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        int status = response.statusCode();
        if (status < 200 || status >= 300) {
            String body = response.body() != null ? response.body() : "";
            if (body.length() > 300) {
                body = body.substring(0, 300) + "...";
            }
            throw new IllegalStateException("Brevo API returned HTTP " + status + (body.isBlank() ? "" : ": " + body));
        }
    }

    private String row(String label, String valueHtml) {
        return "<tr><td style=\"padding:8px 10px;border:1px solid #e5e7eb;background:#f9fafb;width:40%;color:#374151;\">"
            + escape(label) + "</td><td style=\"padding:8px 10px;border:1px solid #e5e7eb;color:#111827;\">"
            + valueHtml + "</td></tr>";
    }

    private String buildEmailTemplate(String accentColor, String title, String contentHtml) {
        return """
            <!doctype html>
            <html><body style="font-family:-apple-system,BlinkMacSystemFont,'Segoe UI',Roboto,sans-serif;background:#f3f4f6;margin:0;padding:24px;">
              <div style="max-width:580px;margin:0 auto;background:#ffffff;border-radius:10px;overflow:hidden;border:1px solid #e5e7eb;">
                <div style="background:%s;color:#ffffff;padding:18px 24px;">
                  <div style="font-size:18px;font-weight:700;">Maatram Foundation · Campus360</div>
                  <div style="font-size:13px;opacity:0.92;">%s</div>
                </div>
                <div style="padding:24px;color:#1f2937;font-size:14px;line-height:1.6;">%s</div>
                <div style="background:#f9fafb;padding:14px 24px;font-size:12px;color:#6b7280;border-top:1px solid #e5e7eb;">
                  This is an automated message from Campus360. Please do not reply directly to this email.
                </div>
              </div>
            </body></html>
            """.formatted(accentColor, escape(title), contentHtml);
    }

    private String escape(String s) {
        if (s == null) return "";
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
    }
}
