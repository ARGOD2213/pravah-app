package com.pravah.backend.service;

import com.pravah.backend.dto.CreateEmployeeRequest;
import com.pravah.backend.dto.EmployeeResponse;
import com.pravah.backend.entity.Employee;
import com.pravah.backend.exception.AlreadyExistsException;
import com.pravah.backend.exception.EmployeeNotFoundException;
import com.pravah.backend.repository.EmployeeRepository;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

// Employee master data: HR onboarding and profile reads.
@Service
public class EmployeeService {

    public static final String ROLE_ADMIN = "ROLE_ADMIN";

    private final EmployeeRepository employeeRepository;

    public EmployeeService(EmployeeRepository employeeRepository) {
        this.employeeRepository = employeeRepository;
    }

    // HR / ADMIN adds a new employee. The employee is NOT active yet; they
    // activate their own login later with the OTP flow (ActivationService).
    // callerIsAdmin: only an ADMIN may create another ADMIN, otherwise an HR
    // user could give someone (or a second account of their own) full admin rights.
    @Transactional
    public EmployeeResponse createEmployee(CreateEmployeeRequest request, boolean callerIsAdmin) {
        String email = request.getEmail().trim().toLowerCase(Locale.ROOT);
        String employeeCode = request.getEmployeeCode().trim().toUpperCase(Locale.ROOT);
        String roleName = toRoleName(request.getRole());

        if (ROLE_ADMIN.equals(roleName) && !callerIsAdmin) {
            throw new AccessDeniedException("Only an ADMIN can create an employee with role ADMIN");
        }

        // Friendly checks for a clear 409 message. The UNIQUE constraints on
        // pt_employee.email / employee_code still protect against two HR users
        // creating the same employee at the same moment (-> 409 from
        // GlobalExceptionHandler.handleConstraintViolation).
        if (employeeRepository.existsByEmail(email)) {
            throw new AlreadyExistsException("An employee with email " + email + " already exists");
        }
        if (employeeRepository.existsByEmployeeCode(employeeCode)) {
            throw new AlreadyExistsException("An employee with code " + employeeCode + " already exists");
        }

        Employee employee = new Employee();
        employee.setFirstName(request.getFirstName().trim());
        employee.setLastName(request.getLastName());
        employee.setEmail(email);
        employee.setMobileNumber(request.getMobileNumber());
        employee.setDesignation(request.getDesignation());
        employee.setDepartment(request.getDepartment());
        employee.setJoiningDate(request.getJoiningDate());
        employee.setEmployeeCode(employeeCode);
        employee.setAssignedRole(roleName);
        employee.setActive(false);

        Employee saved = employeeRepository.saveAndFlush(employee);
        return EmployeeResponse.from(saved);
    }

    @Transactional(readOnly = true)
    public List<EmployeeResponse> getAllEmployees() {
        List<EmployeeResponse> result = new ArrayList<>();
        for (Employee employee : employeeRepository.findAll()) {
            result.add(EmployeeResponse.from(employee));
        }
        return result;
    }

    // The logged-in user's own profile. The email comes from the JWT (set by
    // JwtFilter), never from the request, so a user can only see themselves.
    @Transactional(readOnly = true)
    public EmployeeResponse getEmployeeByEmail(String email) {
        Employee employee = employeeRepository.findByEmail(email)
                .orElseThrow(() -> new EmployeeNotFoundException("Employee not found with email: " + email));
        return EmployeeResponse.from(employee);
    }

    // "hr" -> "ROLE_HR", empty -> "ROLE_EMPLOYEE"
    private String toRoleName(String role) {
        if (role == null || role.isBlank()) {
            return "ROLE_EMPLOYEE";
        }
        return "ROLE_" + role.trim().toUpperCase(Locale.ROOT);
    }
}
