package com.pravah.backend.controller;

import com.pravah.backend.dto.CreateEmployeeRequest;
import com.pravah.backend.dto.EmployeeResponse;
import com.pravah.backend.service.EmployeeService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

// Who may call what is configured in SecurityConfig:
//   GET  /api/employees/me -> any logged-in user
//   GET  /api/employees    -> ROLE_HR or ROLE_ADMIN
//   POST /api/employees    -> ROLE_HR or ROLE_ADMIN (only ADMIN may create an ADMIN)
@RestController
@RequestMapping("/api/employees")
public class EmployeeController {

    private final EmployeeService employeeService;

    public EmployeeController(EmployeeService employeeService) {
        this.employeeService = employeeService;
    }

    // Spring passes the Authentication that JwtFilter put in the SecurityContext.
    // authentication.getName() is the email inside the verified JWT.
    @GetMapping("/me")
    public EmployeeResponse getMyProfile(Authentication authentication) {
        return employeeService.getEmployeeByEmail(authentication.getName());
    }

    @GetMapping
    public List<EmployeeResponse> getAllEmployees() {
        return employeeService.getAllEmployees();
    }

    @PostMapping
    public ResponseEntity<EmployeeResponse> createEmployee(@Valid @RequestBody CreateEmployeeRequest request,
                                                           Authentication authentication) {
        boolean callerIsAdmin = hasRole(authentication, EmployeeService.ROLE_ADMIN);
        EmployeeResponse created = employeeService.createEmployee(request, callerIsAdmin);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    private boolean hasRole(Authentication authentication, String roleName) {
        for (GrantedAuthority authority : authentication.getAuthorities()) {
            if (roleName.equals(authority.getAuthority())) {
                return true;
            }
        }
        return false;
    }
}
