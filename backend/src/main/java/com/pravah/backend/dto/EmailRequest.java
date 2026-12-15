package com.pravah.backend.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

// Body of POST /api/activation/send-otp
@Data
public class EmailRequest {
    @NotBlank(message = "email is required")
    @Email(message = "email must be a valid email address")
    private String email;
}
