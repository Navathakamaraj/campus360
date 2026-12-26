package com.campus360.service;

import com.campus360.dto.AuthDtos.*;
import com.campus360.security.AuthenticatedPrincipal;
import java.util.Map;

public interface AuthService {
    LoginResponse login(LoginRequest request);
    UserSummary currentUser(AuthenticatedPrincipal principal);
    Map<String, Object> requestApplicantOtp(String email);
    OtpVerifyResponse verifyApplicantOtp(String email, String code);
}
