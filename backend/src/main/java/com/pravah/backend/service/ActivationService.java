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
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

// Account activation for employees that HR has already added:
//   1. sendMfaOtp(email)            -> a 6-digit OTP is stored and sent
//   2. verifyAndSignup(email, otp, password) -> OTP checked, login account created
@Service
public class ActivationService {

    static final int OTP_VALID_MINUTES = 10;
    static final int MAX_FAILED_ATTEMPTS = 5;
    static final String DEFAULT_ROLE = "ROLE_EMPLOYEE";

    // SecureRandom, not Random: OTPs must not be guessable from earlier values.
    private static final SecureRandom RANDOM = new SecureRandom();

    private final EmployeeRepository employeeRepository;
    private final EmployeeOtpRepository otpRepository;
    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final OtpSender otpSender;
    private final PasswordEncoder passwordEncoder;

    public ActivationService(EmployeeRepository employeeRepository, EmployeeOtpRepository otpRepository,
            UserRepository userRepository, RoleRepository roleRepository,
            OtpSender otpSender, PasswordEncoder passwordEncoder) {
        this.employeeRepository = employeeRepository;
        this.otpRepository = otpRepository;
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.otpSender = otpSender;
        this.passwordEncoder = passwordEncoder;
    }

    // @Transactional: cancelling the old OTPs and saving the new one happen
    // together - either both are saved or neither.
    @Transactional
    public void sendMfaOtp(String email) {
        String normalizedEmail = normalizeEmail(email);
        Employee employee = findEmployee(normalizedEmail);

        if (employee.isActive()) {
            throw new AlreadyExistsException("Account is already activated. Please login.");
        }

        // Only the newest OTP should work, so older unused ones are cancelled.
        List<EmployeeOtp> oldOtps = otpRepository.findUnusedOtps(employee.getEmpId());
        for (EmployeeOtp oldOtp : oldOtps) {
            oldOtp.setUsed(true);
        }

        EmployeeOtp employeeOtp = new EmployeeOtp();
        employeeOtp.setEmployee(employee);
        employeeOtp.setOtpCode(generateOtp());
        employeeOtp.setExpiryTime(LocalDateTime.now().plusMinutes(OTP_VALID_MINUTES));
        otpRepository.save(employeeOtp);

        otpSender.sendOtp(normalizedEmail, employeeOtp.getOtpCode());
    }

    // @Transactional: marking the OTP used, creating the user and activating
    // the employee are one unit. If creating the user fails (for example the
    // unique emp_id constraint fires because of a parallel request), the OTP is
    // NOT left marked as used - everything rolls back together.
    //
    // noRollbackFor = InvalidOtpException: a wrong OTP must still COMMIT the
    // increased failed-attempt counter. Without this, throwing the exception
    // would roll the counter back and the attempt limit would never trigger.
    @Transactional(noRollbackFor = InvalidOtpException.class)
    public void verifyAndSignup(String email, String otp, String password) {
        String normalizedEmail = normalizeEmail(email);
        Employee employee = findEmployee(normalizedEmail);

        // Check this first so an already-activated employee does not burn an OTP.
        if (userRepository.findByEmployeeEmail(normalizedEmail).isPresent()) {
            throw new AlreadyExistsException("User already exists!");
        }

        // Locks the OTP row (SELECT ... FOR UPDATE), see EmployeeOtpRepository.
        Optional<EmployeeOtp> usableOtp =
                otpRepository.findUsableOtpForUpdate(employee.getEmpId(), otp, LocalDateTime.now());
        if (usableOtp.isEmpty()) {
            recordFailedAttempt(employee);
            throw new InvalidOtpException("Invalid or Expired OTP");
        }
        usableOtp.get().setUsed(true);

        User user = new User();
        user.setEmployee(employee);
        user.setPassword(passwordEncoder.encode(password));  // BCrypt hash, never the plain password
        user.setRoles(Collections.singleton(findOrCreateRole(roleFor(employee))));
        // saveAndFlush sends the INSERT now, so a duplicate account is detected
        // here (unique emp_id) and the whole transaction rolls back.
        userRepository.saveAndFlush(user);

        employee.setActive(true);
    }

    // Counts the wrong guess; after MAX_FAILED_ATTEMPTS the open OTP is cancelled
    // and the employee must request a new one.
    private void recordFailedAttempt(Employee employee) {
        otpRepository.incrementFailedAttempts(employee.getEmpId());
        otpRepository.cancelOtpsWithTooManyFailures(employee.getEmpId(), MAX_FAILED_ATTEMPTS);
    }

    private Employee findEmployee(String normalizedEmail) {
        return employeeRepository.findByEmail(normalizedEmail)
                .orElseThrow(() -> new EmployeeNotFoundException("Employee not found with email: " + normalizedEmail));
    }

    private String roleFor(Employee employee) {
        if (employee.getAssignedRole() == null || employee.getAssignedRole().isBlank()) {
            return DEFAULT_ROLE;
        }
        return employee.getAssignedRole();
    }

    private Role findOrCreateRole(String roleName) {
        Optional<Role> existingRole = roleRepository.findByRoleName(roleName);
        if (existingRole.isPresent()) {
            return existingRole.get();
        }
        Role role = new Role();
        role.setRoleName(roleName);
        return roleRepository.save(role);
    }

    // 000000 - 999999, always 6 characters.
    String generateOtp() {
        int number = RANDOM.nextInt(1_000_000);
        return String.format("%06d", number);
    }

    static String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }
}
