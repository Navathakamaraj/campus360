package com.campus360.repository;

import com.campus360.entity.EmailOtp;
import org.springframework.data.jpa.repository.JpaRepository;
import java.time.Instant;
import java.util.Optional;

public interface EmailOtpRepository extends JpaRepository<EmailOtp, Long> {
    Optional<EmailOtp> findFirstByEmailIgnoreCaseAndUsedFalseOrderByCreatedAtDesc(String email);
    long countByEmailIgnoreCaseAndCreatedAtAfter(String email, Instant since);
}
