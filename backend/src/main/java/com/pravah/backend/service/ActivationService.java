package com.pravah.backend.service;

import com.pravah.backend.entity.Employee;
import com.pravah.backend.entity.EmployeeOtp;
import com.pravah.backend.entity.Role;
import com.pravah.backend.entity.User;
import com.pravah.backend.repository.EmployeeOtpRepository;
import com.pravah.backend.repository.EmployeeRepository;
import com.pravah.backend.repository.RoleRepository;
import com.pravah.backend.repository.UserRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.Random;

@Service
public class ActivationService {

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

    public void sendMfaOtp(String email) {
        Employee employee = employeeRepository.findByEmail(email)
                .orElseThrow(() -> new RuntimeException("Employee not found with email: " + email));

        String otp = String.format("%06d", new Random().nextInt(999999));

        EmployeeOtp employeeOtp = new EmployeeOtp();
        employeeOtp.setEmployee(employee);
        employeeOtp.setOtpCode(otp);
        employeeOtp.setExpiryTime(LocalDateTime.now().plusMinutes(10)); // 10 min expiry
        otpRepository.save(employeeOtp);

        otpSender.sendOtp(email, otp);
    }

    public void verifyAndSignup(String email, String otp, String password) {
        Employee employee = employeeRepository.findByEmail(email)
                .orElseThrow(() -> new RuntimeException("Employee not found"));

        // Validate OTP (Simple logic: find latest unused OTP)
        // In prod, use a proper query to find by empId and Code
        EmployeeOtp validOtp = otpRepository.findAll().stream()
                .filter(o -> o.getEmployee().getEmpId().equals(employee.getEmpId()))
                .filter(o -> o.getOtpCode().equals(otp))
                .filter(o -> !o.isUsed())
                .filter(o -> o.getExpiryTime().isAfter(LocalDateTime.now()))
                .findFirst()
                .orElseThrow(() -> new RuntimeException("Invalid or Expired OTP"));

        // Mark OTP used
        validOtp.setUsed(true);
        otpRepository.save(validOtp);

        // Create User
        if (userRepository.findByEmployeeEmail(email).isPresent()) {
            throw new RuntimeException("User already exists!");
        }

        User user = new User();
        user.setEmployee(employee);
        user.setPassword(passwordEncoder.encode(password));

        // Default role: EMPLOYEE
        Role role = roleRepository.findByRoleName("ROLE_EMPLOYEE")
                .orElseGet(() -> {
                    Role r = new Role();
                    r.setRoleName("ROLE_EMPLOYEE");
                    return roleRepository.save(r);
                });

        user.setRoles(Collections.singleton(role));

        userRepository.save(user);

        // Activate Employee
        employee.setActive(true);
        employeeRepository.save(employee);
    }
}
