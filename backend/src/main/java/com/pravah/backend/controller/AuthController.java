package com.pravah.backend.controller;

import com.pravah.backend.dto.AuthRequest;
import com.pravah.backend.dto.AuthResponse;
import com.pravah.backend.security.JwtUtils;
import com.pravah.backend.service.CustomUserDetailsService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
@CrossOrigin(origins = "*") // Allow React Frontend
public class AuthController {

    private final AuthenticationManager authenticationManager;
    private final JwtUtils jwtUtils;
    private final CustomUserDetailsService userDetailsService;

    public AuthController(AuthenticationManager authenticationManager, JwtUtils jwtUtils,
            CustomUserDetailsService userDetailsService) {
        this.authenticationManager = authenticationManager;
        this.jwtUtils = jwtUtils;
        this.userDetailsService = userDetailsService;
    }

    @PostMapping("/login")
    public ResponseEntity<?> login(@RequestBody AuthRequest authRequest) {
        try {
            Authentication authentication = authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(authRequest.getEmail(), authRequest.getPassword()));

            UserDetails userDetails = (UserDetails) authentication.getPrincipal();

            // Extract role (assuming single role for now)
            String role = userDetails.getAuthorities().stream().findFirst().get().getAuthority();

            String jwt = jwtUtils.generateToken(userDetails.getUsername(), role);

            return ResponseEntity.ok(new AuthResponse(jwt, "Login Successful"));

        } catch (Exception e) {
            return ResponseEntity.status(401).body("Invalid Email or Password");
        }
    }
}
