package com.campus360.controller;

import com.campus360.dto.AuthDtos.*;
import com.campus360.security.AuthenticatedPrincipal;
import com.campus360.security.SecurityUtils;
import com.campus360.service.AuthService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@Tag(name = "Authentication", description = "Staff login/logout and applicant OTP verification")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/auth/login")
    @Operation(summary = "Authenticate staff/admin user and receive JWT")
    public LoginResponse login(@Valid @RequestBody LoginRequest request) {
        return authService.login(request);
    }

    @PostMapping("/auth/logout")
    @Operation(summary = "Stateless logout acknowledgement")
    public ResponseEntity<Map<String, Object>> logout() {
        return ResponseEntity.ok(Map.of("ok", true, "message", "Logged out"));
    }

    @GetMapping("/auth/me")
    @Operation(summary = "Return the currently authenticated user")
    public UserSummary me() {
        AuthenticatedPrincipal principal = SecurityUtils.requireAuthenticated();
        return authService.currentUser(principal);
    }

    @PostMapping("/public/applicant/request-otp")
    @Operation(summary = "Send a real 6-digit OTP email for applicant/student/alumni login")
    public Map<String, Object> requestOtp(@Valid @RequestBody OtpRequest request) {
        return authService.requestApplicantOtp(request.email());
    }

    @PostMapping("/public/applicant/verify-otp")
    @Operation(summary = "Verify OTP and issue a scoped portal JWT")
    public OtpVerifyResponse verifyOtp(@Valid @RequestBody OtpVerifyRequest request) {
        return authService.verifyApplicantOtp(request.email(), request.code());
    }
}
