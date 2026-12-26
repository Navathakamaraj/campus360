package com.campus360.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import java.util.List;

public class AuthDtos {

    public record LoginRequest(
        @NotBlank(message = "Email is required") @Email(message = "Enter a valid email address") String email,
        @NotBlank(message = "Password is required") String password
    ) {}

    public record UserSummary(Long id, String name, String email, String user_type, List<String> roles) {}

    public record LoginResponse(String token, UserSummary user) {}

    public record OtpRequest(@NotBlank(message = "Email is required") @Email(message = "Enter a valid email address") String email) {}

    public record OtpVerifyRequest(
        @NotBlank(message = "Email is required") @Email(message = "Enter a valid email address") String email,
        @NotBlank(message = "Verification code is required") String code
    ) {}

    public record OtpVerifyResponse(String email, boolean verified, String token) {}
}
