package com.pravah.backend.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

// Body of POST /api/auth/login
@Data
public class AuthRequest {
    @NotBlank(message = "email is required")
    private String email;

    @NotBlank(message = "password is required")
    private String password;
}
