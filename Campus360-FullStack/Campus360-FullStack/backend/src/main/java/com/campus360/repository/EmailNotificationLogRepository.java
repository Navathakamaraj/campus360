package com.campus360.repository;

import com.campus360.entity.EmailNotificationLog;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface EmailNotificationLogRepository extends JpaRepository<EmailNotificationLog, Long> {
    boolean existsByIdempotencyKeyAndStatus(String idempotencyKey, String status);
    Optional<EmailNotificationLog> findByIdempotencyKey(String idempotencyKey);
}
