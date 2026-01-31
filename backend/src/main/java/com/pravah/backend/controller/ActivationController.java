package com.pravah.backend.controller;

import com.pravah.backend.service.ActivationService;
import lombok.Data;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/activation")
@CrossOrigin(origins = "*")
public class ActivationController {

    private final ActivationService activationService;

    public ActivationController(ActivationService activationService) {
        this.activationService = activationService;
    }

    @PostMapping("/send-otp")
    public ResponseEntity<?> sendOtp(@RequestBody EmailRequest request) {
        try {
            activationService.sendMfaOtp(request.getEmail());
            return ResponseEntity.ok("OTP Sent Successfully (Check Console/Email)");
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body(e.getMessage());
        }
    }

    @PostMapping("/signup")
    public ResponseEntity<?> signup(@RequestBody SignupRequest request) {
        try {
            activationService.verifyAndSignup(request.getEmail(), request.getOtp(), request.getPassword());
            return ResponseEntity.ok("Account Activated Successfully. You can now login.");
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body(e.getMessage());
        }
    }
}

@Data
class EmailRequest {
    private String email;
}

@Data
class SignupRequest {
    private String email;
    private String otp;
    private String password;
}
