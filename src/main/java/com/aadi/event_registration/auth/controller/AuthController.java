package com.aadi.event_registration.auth.controller;

import com.aadi.event_registration.auth.dto.request.EmailRequest;
import com.aadi.event_registration.auth.dto.request.LoginRequest;
import com.aadi.event_registration.auth.dto.request.RefreshRequest;
import com.aadi.event_registration.auth.dto.request.RegisterRequest;
import com.aadi.event_registration.auth.dto.request.ResetPasswordRequest;
import com.aadi.event_registration.auth.dto.response.LoginResponse;
import com.aadi.event_registration.auth.dto.response.RegisterResponse;
import com.aadi.event_registration.auth.dto.response.UserResponse;
import com.aadi.event_registration.security.CustomUserDetails;
import com.aadi.event_registration.auth.service.UserService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.security.core.annotation.AuthenticationPrincipal;

import java.util.Map;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {
    private final UserService userService;

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    @ApiResponse(responseCode = "400", description = "Validation or request error",
            content = @Content(mediaType = "application/json",
                    schema = @Schema(implementation = com.aadi.event_registration.common.dto.ApiError.class),
                    examples = @ExampleObject(value = "{\"code\":\"VALIDATION_FAILED\",\"message\":\"Request validation failed\",\"traceId\":\"...\",\"timestamp\":\"...\"}")))
    public RegisterResponse register(@Valid @RequestBody RegisterRequest request) {
        return userService.register(request);
    }

    @PostMapping("/login")
    public LoginResponse login(@Valid @RequestBody LoginRequest request, HttpServletRequest servletRequest) {
        return userService.login(request, servletRequest.getRemoteAddr());
    }

    @Deprecated
    @GetMapping("/me")
    public UserResponse legacyMe(@AuthenticationPrincipal CustomUserDetails principal) {
        return new UserResponse(principal.getId(), null, principal.getEmail(), principal.getRole());
    }

    @GetMapping("/verify-email")
    public Map<String, String> verifyEmail(@RequestParam String token) {
        userService.verifyEmail(token);
        return Map.of("status", "VERIFIED");
    }

    @PostMapping("/resend-verification")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public void resendVerification(@Valid @RequestBody EmailRequest request) {
        userService.resendVerification(request.email());
    }

    @PostMapping("/refresh")
    public LoginResponse refresh(@Valid @RequestBody RefreshRequest request) {
        return userService.refresh(request.refreshToken());
    }

    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void logout(@Valid @RequestBody RefreshRequest request) {
        userService.logout(request.refreshToken());
    }

    @PostMapping("/forgot-password")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public void forgotPassword(@Valid @RequestBody EmailRequest request) {
        userService.forgotPassword(request.email());
    }

    @PostMapping("/reset-password")
    public Map<String, String> resetPassword(@Valid @RequestBody ResetPasswordRequest request) {
        userService.resetPassword(request);
        return Map.of("status", "PASSWORD_RESET");
    }

    @GetMapping("/reset-password")
    public Map<String, String> beginPasswordReset(@RequestParam String token) {
        return Map.of("token", token, "instruction", "Submit this token and a newPassword to POST /api/auth/reset-password");
    }
}
