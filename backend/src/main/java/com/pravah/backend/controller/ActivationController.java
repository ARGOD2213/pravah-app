package com.pravah.backend.controller;

import com.pravah.backend.dto.EmailRequest;
import com.pravah.backend.dto.SignupRequest;
import com.pravah.backend.service.ActivationService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

// Public endpoints (no token needed) for first-time account activation.
// Errors (404 unknown email, 409 already active, 400 bad OTP) are thrown by
// ActivationService and turned into ProblemDetail by GlobalExceptionHandler.
@RestController
@RequestMapping("/api/activation")
public class ActivationController {

    private final ActivationService activationService;

    public ActivationController(ActivationService activationService) {
        this.activationService = activationService;
    }

    @PostMapping("/send-otp")
    public ResponseEntity<String> sendOtp(@Valid @RequestBody EmailRequest request) {
        activationService.sendMfaOtp(request.getEmail());
        return ResponseEntity.ok("OTP Sent Successfully (Check Console/Email)");
    }

    @PostMapping("/signup")
    public ResponseEntity<String> signup(@Valid @RequestBody SignupRequest request) {
        activationService.verifyAndSignup(request.getEmail(), request.getOtp(), request.getPassword());
        return ResponseEntity.ok("Account Activated Successfully. You can now login.");
    }
}
