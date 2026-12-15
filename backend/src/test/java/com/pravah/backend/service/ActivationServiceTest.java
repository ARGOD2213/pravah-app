package com.pravah.backend.service;

import com.pravah.backend.entity.Employee;
import com.pravah.backend.entity.EmployeeOtp;
import com.pravah.backend.entity.Role;
import com.pravah.backend.entity.User;
import com.pravah.backend.exception.AlreadyExistsException;
import com.pravah.backend.exception.EmployeeNotFoundException;
import com.pravah.backend.exception.InvalidOtpException;
import com.pravah.backend.repository.EmployeeOtpRepository;
import com.pravah.backend.repository.EmployeeRepository;
import com.pravah.backend.repository.RoleRepository;
import com.pravah.backend.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

// Unit tests for the activation rules. All repositories are Mockito mocks.
class ActivationServiceTest {

    private EmployeeRepository employeeRepository;
    private EmployeeOtpRepository otpRepository;
    private UserRepository userRepository;
    private RoleRepository roleRepository;
    private OtpSender otpSender;
    private PasswordEncoder passwordEncoder;
    private ActivationService activationService;

    private Employee employee;

    @BeforeEach
    void setUp() {
        employeeRepository = mock(EmployeeRepository.class);
        otpRepository = mock(EmployeeOtpRepository.class);
        userRepository = mock(UserRepository.class);
        roleRepository = mock(RoleRepository.class);
        otpSender = mock(OtpSender.class);
        passwordEncoder = mock(PasswordEncoder.class);
        activationService = new ActivationService(employeeRepository, otpRepository, userRepository,
                roleRepository, otpSender, passwordEncoder);

        employee = new Employee();
        employee.setEmpId(1L);
        employee.setEmail("pavan@example.com");
        employee.setFirstName("Pavan");
        when(employeeRepository.findByEmail("pavan@example.com")).thenReturn(Optional.of(employee));
    }

    @Test
    void sendOtpForUnknownEmailThrowsNotFound() {
        when(employeeRepository.findByEmail("nobody@example.com")).thenReturn(Optional.empty());

        assertThrows(EmployeeNotFoundException.class, () -> activationService.sendMfaOtp("nobody@example.com"));
        verify(otpSender, never()).sendOtp(anyString(), anyString());
    }

    @Test
    void sendOtpForActiveEmployeeIsRejected() {
        employee.setActive(true);

        assertThrows(AlreadyExistsException.class, () -> activationService.sendMfaOtp("pavan@example.com"));
        verify(otpRepository, never()).save(any());
    }

    @Test
    void sendOtpStoresSixDigitOtpValidTenMinutesAndCancelsOldOnes() {
        EmployeeOtp oldOtp = new EmployeeOtp();
        when(otpRepository.findUnusedOtps(1L)).thenReturn(List.of(oldOtp));

        // email is trimmed and lower-cased before lookup
        activationService.sendMfaOtp("  Pavan@Example.com ");

        ArgumentCaptor<EmployeeOtp> saved = ArgumentCaptor.forClass(EmployeeOtp.class);
        verify(otpRepository).save(saved.capture());
        String otp = saved.getValue().getOtpCode();
        assertTrue(otp.matches("\\d{6}"));
        assertTrue(saved.getValue().getExpiryTime().isAfter(LocalDateTime.now().plusMinutes(9)));
        assertTrue(oldOtp.isUsed());
        verify(otpSender).sendOtp("pavan@example.com", otp);
    }

    @Test
    void generatedOtpIsAlwaysSixDigits() {
        for (int i = 0; i < 200; i++) {
            assertTrue(activationService.generateOtp().matches("\\d{6}"));
        }
    }

    @Test
    void signupWithWrongOrExpiredOtpFails() {
        when(otpRepository.findUsableOtpForUpdate(eq(1L), eq("111111"), any())).thenReturn(Optional.empty());

        assertThrows(InvalidOtpException.class,
                () -> activationService.verifyAndSignup("pavan@example.com", "111111", "Secret@123"));
        verify(userRepository, never()).saveAndFlush(any());
        assertFalse(employee.isActive());
        // the wrong guess is counted, and OTPs over the limit are cancelled
        verify(otpRepository).incrementFailedAttempts(1L);
        verify(otpRepository).cancelOtpsWithTooManyFailures(1L, ActivationService.MAX_FAILED_ATTEMPTS);
    }

    @Test
    void signupWhenAccountExistsFailsWithoutConsumingTheOtp() {
        when(userRepository.findByEmployeeEmail("pavan@example.com")).thenReturn(Optional.of(new User()));

        assertThrows(AlreadyExistsException.class,
                () -> activationService.verifyAndSignup("pavan@example.com", "123456", "Secret@123"));
        verify(otpRepository, never()).findUsableOtpForUpdate(any(), any(), any());
    }

    @Test
    void signupCreatesUserWithHashedPasswordAndAssignedRoleAndActivatesEmployee() {
        employee.setAssignedRole("ROLE_HR");
        EmployeeOtp otp = new EmployeeOtp();
        when(otpRepository.findUsableOtpForUpdate(eq(1L), eq("123456"), any())).thenReturn(Optional.of(otp));
        Role hrRole = new Role();
        hrRole.setRoleName("ROLE_HR");
        when(roleRepository.findByRoleName("ROLE_HR")).thenReturn(Optional.of(hrRole));
        when(passwordEncoder.encode("Secret@123")).thenReturn("bcrypt-hash");

        activationService.verifyAndSignup("pavan@example.com", "123456", "Secret@123");

        ArgumentCaptor<User> savedUser = ArgumentCaptor.forClass(User.class);
        verify(userRepository).saveAndFlush(savedUser.capture());
        assertEquals("bcrypt-hash", savedUser.getValue().getPassword());
        assertEquals("ROLE_HR", savedUser.getValue().getRoles().iterator().next().getRoleName());
        assertTrue(otp.isUsed());
        assertTrue(employee.isActive());
    }

    @Test
    void signupForEmployeeWithoutAssignedRoleGetsEmployeeRole() {
        employee.setAssignedRole(null);
        when(otpRepository.findUsableOtpForUpdate(eq(1L), eq("123456"), any()))
                .thenReturn(Optional.of(new EmployeeOtp()));
        when(roleRepository.findByRoleName("ROLE_EMPLOYEE")).thenReturn(Optional.empty());
        when(roleRepository.save(any(Role.class))).thenAnswer(call -> call.getArgument(0));

        activationService.verifyAndSignup("pavan@example.com", "123456", "Secret@123");

        ArgumentCaptor<User> savedUser = ArgumentCaptor.forClass(User.class);
        verify(userRepository).saveAndFlush(savedUser.capture());
        assertEquals("ROLE_EMPLOYEE", savedUser.getValue().getRoles().iterator().next().getRoleName());
    }
}
