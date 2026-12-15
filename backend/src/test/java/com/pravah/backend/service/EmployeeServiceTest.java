package com.pravah.backend.service;

import com.pravah.backend.dto.CreateEmployeeRequest;
import com.pravah.backend.dto.EmployeeResponse;
import com.pravah.backend.entity.Employee;
import com.pravah.backend.exception.AlreadyExistsException;
import com.pravah.backend.exception.EmployeeNotFoundException;
import com.pravah.backend.repository.EmployeeRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;

import java.time.LocalDate;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class EmployeeServiceTest {

    private EmployeeRepository employeeRepository;
    private EmployeeService employeeService;

    @BeforeEach
    void setUp() {
        employeeRepository = mock(EmployeeRepository.class);
        employeeService = new EmployeeService(employeeRepository);
        when(employeeRepository.saveAndFlush(any(Employee.class))).thenAnswer(call -> call.getArgument(0));
    }

    private CreateEmployeeRequest request(String email, String code, String role) {
        CreateEmployeeRequest request = new CreateEmployeeRequest();
        request.setFirstName("Asha");
        request.setEmail(email);
        request.setEmployeeCode(code);
        request.setJoiningDate(LocalDate.of(2026, 1, 5));
        request.setRole(role);
        return request;
    }

    @Test
    void createNormalizesEmailCodeAndRoleAndLeavesEmployeeInactive() {
        EmployeeResponse created = employeeService.createEmployee(request(" Asha@Pravah.com ", "emp010", "hr"), false);

        assertEquals("asha@pravah.com", created.getEmail());
        assertEquals("EMP010", created.getEmployeeCode());
        assertEquals("ROLE_HR", created.getRole());
        assertFalse(created.isActive());
    }

    @Test
    void createWithoutRoleDefaultsToEmployee() {
        EmployeeResponse created = employeeService.createEmployee(request("a@pravah.com", "EMP011", null), false);

        assertEquals("ROLE_EMPLOYEE", created.getRole());
    }

    @Test
    void duplicateEmailIsRejected() {
        when(employeeRepository.existsByEmail("a@pravah.com")).thenReturn(true);

        assertThrows(AlreadyExistsException.class,
                () -> employeeService.createEmployee(request("A@pravah.com", "EMP012", null), false));
        verify(employeeRepository, never()).saveAndFlush(any());
    }

    @Test
    void duplicateEmployeeCodeIsRejected() {
        when(employeeRepository.existsByEmployeeCode("EMP001")).thenReturn(true);

        assertThrows(AlreadyExistsException.class,
                () -> employeeService.createEmployee(request("new@pravah.com", "emp001", null), false));
    }

    @Test
    void onlyAdminCanCreateAnAdmin() {
        assertThrows(AccessDeniedException.class,
                () -> employeeService.createEmployee(request("boss@pravah.com", "EMP020", "ADMIN"), false));
        verify(employeeRepository, never()).saveAndFlush(any());

        EmployeeResponse created = employeeService.createEmployee(request("boss@pravah.com", "EMP020", "ADMIN"), true);
        assertEquals("ROLE_ADMIN", created.getRole());
    }

    @Test
    void profileOfUnknownEmailThrowsNotFound() {
        when(employeeRepository.findByEmail("x@pravah.com")).thenReturn(Optional.empty());

        assertThrows(EmployeeNotFoundException.class, () -> employeeService.getEmployeeByEmail("x@pravah.com"));
    }
}
