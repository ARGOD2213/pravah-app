package com.pravah.backend.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import java.time.LocalDate;

// One row per employee in the HR master table.
// email and employee_code are UNIQUE in the database: that is the final guard
// against duplicate employees, even if two HR users submit at the same moment.
@Entity
@Table(name = "pt_employee")
@Getter
@Setter
public class Employee {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "emp_id")
    private Long empId;

    @Column(name = "first_name", nullable = false)
    private String firstName;

    @Column(name = "last_name")
    private String lastName;

    @Column(name = "email", unique = true, nullable = false)
    private String email;

    @Column(name = "mobile_number")
    private String mobileNumber;

    @Column(name = "designation")
    private String designation;

    @Column(name = "department")
    private String department;

    @Column(name = "joining_date")
    private LocalDate joiningDate;

    // The logic to generate this 'code' (e.g. EMP001) will be in Service
    @Column(name = "employee_code", unique = true)
    private String employeeCode;

    @Column(name = "is_active")
    private boolean isActive = false; // Becomes true after OTP verification

    // Role the user account gets when this employee activates (ROLE_EMPLOYEE,
    // ROLE_HR or ROLE_ADMIN). Chosen by HR when onboarding. Older rows created
    // before this column existed have null, which is treated as ROLE_EMPLOYEE.
    @Column(name = "assigned_role")
    private String assignedRole = "ROLE_EMPLOYEE";
}
