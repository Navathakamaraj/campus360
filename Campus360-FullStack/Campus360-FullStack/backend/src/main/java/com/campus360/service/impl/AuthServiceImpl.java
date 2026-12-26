package com.campus360.service.impl;

import com.campus360.dto.AuthDtos.*;
import com.campus360.entity.EmailOtp;
import com.campus360.entity.Role;
import com.campus360.entity.User;
import com.campus360.exception.*;
import com.campus360.repository.EmailOtpRepository;
import com.campus360.repository.UserRepository;
import com.campus360.security.AuthenticatedPrincipal;
import com.campus360.security.JwtTokenProvider;
import com.campus360.service.AuthService;
import com.campus360.service.EmailService;
import com.campus360.validation.ValidationUtils;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class AuthServiceImpl implements AuthService {

    private static final SecureRandom RANDOM = new SecureRandom();

    private final UserRepository userRepository;
    private final EmailOtpRepository otpRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenProvider jwtTokenProvider;
    private final EmailService emailService;
    private final int otpTtlMinutes;
    private final int otpMaxAttempts;
    private final int otpRateLimitPerHour;

    public AuthServiceImpl(
        UserRepository userRepository,
        EmailOtpRepository otpRepository,
        PasswordEncoder passwordEncoder,
        JwtTokenProvider jwtTokenProvider,
        EmailService emailService,
        @Value("${app.otp.ttl-minutes:5}") int otpTtlMinutes,
        @Value("${app.otp.max-attempts:5}") int otpMaxAttempts,
        @Value("${app.otp.rate-limit-per-hour:10}") int otpRateLimitPerHour
    ) {
        this.userRepository = userRepository;
        this.otpRepository = otpRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtTokenProvider = jwtTokenProvider;
        this.emailService = emailService;
        this.otpTtlMinutes = otpTtlMinutes;
        this.otpMaxAttempts = otpMaxAttempts;
        this.otpRateLimitPerHour = otpRateLimitPerHour;
    }

    @Override
    @Transactional(readOnly = true)
    public LoginResponse login(LoginRequest request) {
        String email = ValidationUtils.normalizeEmail(request.email());
        User user = userRepository.findByEmailIgnoreCase(email)
            .filter(u -> Boolean.TRUE.equals(u.getIsActive()))
            .orElseThrow(() -> new UnauthorizedException("Wrong email or password"));

        if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            throw new UnauthorizedException("Wrong email or password");
        }
        List<String> roles = user.getRoles().stream().map(Role::getName).toList();
        if (roles.isEmpty()) {
            roles = List.of("ADMIN".equalsIgnoreCase(user.getUserType()) ? "ROLE_ADMIN" : "ROLE_STAFF");
        }
        AuthenticatedPrincipal principal = new AuthenticatedPrincipal(
            AuthenticatedPrincipal.Scope.STAFF,
            user.getId(), user.getEmail(), user.getName(), user.getUserType(),
            "", true, roles
        );
        String token = jwtTokenProvider.createStaffToken(principal);
        return new LoginResponse(token, new UserSummary(user.getId(), user.getName(), user.getEmail(), user.getUserType(), roles));
    }

    @Override
    public UserSummary currentUser(AuthenticatedPrincipal principal) {
        List<String> roles = principal.getAuthorities().stream().map(a -> a.getAuthority()).toList();
        return new UserSummary(principal.getUserId(), principal.getName(), principal.getEmail(), principal.getUserType(), roles);
    }

    @Override
    @Transactional
    public Map<String, Object> requestApplicantOtp(String rawEmail) {
        String email = ValidationUtils.normalizeEmail(rawEmail);
        if (!ValidationUtils.isValidEmail(email)) {
            throw new BusinessRuleException("Enter a valid email address");
        }
        long recent = otpRepository.countByEmailIgnoreCaseAndCreatedAtAfter(email, Instant.now().minus(1, ChronoUnit.HOURS));
        if (recent >= otpRateLimitPerHour) {
            throw new RateLimitException("Too many verification code requests. Please try again later.");
        }
        String code = String.format("%06d", RANDOM.nextInt(1_000_000));
        EmailOtp otp = new EmailOtp();
        otp.setEmail(email);
        otp.setOtpHash(passwordEncoder.encode(code));
        otp.setExpiresAt(Instant.now().plus(otpTtlMinutes, ChronoUnit.MINUTES));
        otp.setAttempts(0);
        otp.setUsed(false);
        otpRepository.save(otp);

        // Real Brevo transactional email delivery; never returns OTP code in the API response
        emailService.sendOtpEmail(email, code, otpTtlMinutes);

        Map<String, Object> res = new LinkedHashMap<>();
        res.put("email", email);
        res.put("sent", true);
        res.put("expires_in", otpTtlMinutes * 60);
        return res;
    }

    @Override
    @Transactional(noRollbackFor = {BadRequestException.class, RateLimitException.class})
    public OtpVerifyResponse verifyApplicantOtp(String rawEmail, String rawCode) {
        String email = ValidationUtils.normalizeEmail(rawEmail);
        if (!ValidationUtils.isValidEmail(email)) {
            throw new BusinessRuleException("Enter a valid email address");
        }
        String code = rawCode == null ? "" : rawCode.trim();
        EmailOtp otp = otpRepository.findFirstByEmailIgnoreCaseAndUsedFalseOrderByCreatedAtDesc(email)
            .orElseThrow(() -> new BadRequestException("The code has expired. Request a new one."));

        if (otp.getExpiresAt().isBefore(Instant.now())) {
            otp.setUsed(true);
            otpRepository.save(otp);
            throw new BadRequestException("The code has expired. Request a new one.");
        }
        if (otp.getAttempts() >= otpMaxAttempts) {
            otp.setUsed(true);
            otpRepository.save(otp);
            throw new RateLimitException("Too many incorrect attempts. Request a new code.");
        }
        otp.setAttempts(otp.getAttempts() + 1);
        if (!passwordEncoder.matches(code, otp.getOtpHash())) {
            otpRepository.save(otp);
            throw new BadRequestException("That code is incorrect");
        }
        otp.setUsed(true);
        otpRepository.save(otp);
        String portalToken = jwtTokenProvider.createPortalToken(email);
        return new OtpVerifyResponse(email, true, portalToken);
    }
}
