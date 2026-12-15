package com.pravah.backend.security;

import com.pravah.backend.service.CustomUserDetailsService;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

// Runs once for every request, before Spring Security decides access.
// If the request has "Authorization: Bearer <jwt>" and the token is valid,
// the user is put into the SecurityContext. Otherwise the request continues
// as anonymous, and SecurityConfig answers 401 for protected URLs.
@Component
public class JwtFilter extends OncePerRequestFilter {

    private static final Logger LOG = LoggerFactory.getLogger(JwtFilter.class);
    private static final String BEARER_PREFIX = "Bearer ";

    private final JwtUtils jwtUtils;
    private final CustomUserDetailsService userDetailsService;

    public JwtFilter(JwtUtils jwtUtils, CustomUserDetailsService userDetailsService) {
        this.jwtUtils = jwtUtils;
        this.userDetailsService = userDetailsService;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {

        String authorizationHeader = request.getHeader("Authorization");
        boolean hasBearerToken = authorizationHeader != null && authorizationHeader.startsWith(BEARER_PREFIX);

        if (hasBearerToken && SecurityContextHolder.getContext().getAuthentication() == null) {
            String jwt = authorizationHeader.substring(BEARER_PREFIX.length());
            authenticate(jwt, request);
        }

        chain.doFilter(request, response);
    }

    private void authenticate(String jwt, HttpServletRequest request) {
        try {
            String email = jwtUtils.extractUsername(jwt);

            // Roles are loaded from the database on every request (not taken
            // from the token), so a removed role or deleted user takes effect
            // immediately, even while an old token is still valid.
            UserDetails userDetails = userDetailsService.loadUserByUsername(email);

            UsernamePasswordAuthenticationToken authentication =
                    new UsernamePasswordAuthenticationToken(userDetails, null, userDetails.getAuthorities());
            SecurityContextHolder.getContext().setAuthentication(authentication);
        } catch (JwtException | IllegalArgumentException e) {
            // Bad signature, malformed or expired token: stay anonymous -> 401 later.
            LOG.debug("Rejected JWT on {}: {}", request.getRequestURI(), e.getMessage());
        } catch (UsernameNotFoundException e) {
            // Token is valid but the user no longer exists.
            LOG.debug("JWT user not found on {}", request.getRequestURI());
        }
    }
}
