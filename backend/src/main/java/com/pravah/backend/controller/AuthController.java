package com.pravah.backend.controller;

import com.pravah.backend.dto.AuthRequest;
import com.pravah.backend.dto.AuthResponse;
import com.pravah.backend.security.JwtUtils;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Locale;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthenticationManager authenticationManager;
    private final JwtUtils jwtUtils;

    public AuthController(AuthenticationManager authenticationManager, JwtUtils jwtUtils) {
        this.authenticationManager = authenticationManager;
        this.jwtUtils = jwtUtils;
    }

    // 1. AuthenticationManager loads the user (CustomUserDetailsService) and
    //    compares the BCrypt hash. Wrong email or password -> it throws
    //    AuthenticationException -> 401 from GlobalExceptionHandler.
    // 2. On success we sign a JWT with the email and the role.
    @PostMapping("/login")
    public ResponseEntity<AuthResponse> login(@Valid @RequestBody AuthRequest authRequest) {
        String email = authRequest.getEmail().trim().toLowerCase(Locale.ROOT);
        Authentication authentication = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(email, authRequest.getPassword()));

        UserDetails userDetails = (UserDetails) authentication.getPrincipal();
        String role = firstRole(userDetails);
        String jwt = jwtUtils.generateToken(userDetails.getUsername(), role);

        return ResponseEntity.ok(new AuthResponse(jwt, "Login Successful"));
    }

    // A user has one role today; the token carries it for the frontend.
    private String firstRole(UserDetails userDetails) {
        for (GrantedAuthority authority : userDetails.getAuthorities()) {
            return authority.getAuthority();
        }
        return "ROLE_EMPLOYEE";
    }
}
