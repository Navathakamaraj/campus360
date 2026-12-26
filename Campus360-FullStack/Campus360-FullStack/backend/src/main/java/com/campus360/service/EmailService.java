package com.campus360.service;

import com.campus360.entity.Application;

public interface EmailService {

    record StatusUpdateEmail(
        Long applicationId,
        String applicationNumber,
        String recipientEmail,
        String applicantName,
        String cycleName,
        String toStatus,
        String reason,
        String maaId,
        String department,
        String eventUuid
    ) {}

    void sendOtpEmail(String recipientEmail, String otpCode, int ttlMinutes);
    void sendApplicationConfirmation(Application application);
    boolean sendApplicationStatusUpdate(StatusUpdateEmail notification);
}
