package com.pravah.backend.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.time.LocalDate;

// Body of POST /api/employees (HR / ADMIN onboard a new employee).
@Data
public class CreateEmployeeRequest {
    @NotBlank(message = "firstName is required")
    @Size(max = 100, message = "firstName must be at most 100 characters")
    private String firstName;

    @Size(max = 100, message = "lastName must be at most 100 characters")
    private String lastName;

    @NotBlank(message = "email is required")
    @Email(message = "email must be a valid email address")
    private String email;

    @Pattern(regexp = "^$|^\\+?[0-9]{7,15}$", message = "mobileNumber must be 7 to 15 digits")
    private String mobileNumber;

    private String designation;

    private String department;

    @NotNull(message = "joiningDate is required")
    private LocalDate joiningDate;

    @NotBlank(message = "employeeCode is required")
    @Size(max = 20, message = "employeeCode must be at most 20 characters")
    private String employeeCode;

    // EMPLOYEE, HR or ADMIN. Empty means EMPLOYEE.
    @Pattern(regexp = "^$|(?i)EMPLOYEE|HR|ADMIN", message = "role must be EMPLOYEE, HR or ADMIN")
    private String role;
}
