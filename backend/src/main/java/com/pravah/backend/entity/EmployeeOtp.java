package com.pravah.backend.entity;

import jakarta.persistence.*;
import lombok.Data;
import java.time.LocalDateTime;

// One row per OTP sent for account activation.
// An OTP can be used once (is_used) and only until expiry_time.
@Entity
@Table(name = "pt_employee_otp")
@Data
public class EmployeeOtp {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "otp_id")
    private Long otpId;

    @ManyToOne
    @JoinColumn(name = "emp_id", nullable = false)
    private Employee employee;

    @Column(name = "otp_code", nullable = false)
    private String otpCode;

    @Column(name = "expiry_time", nullable = false)
    private LocalDateTime expiryTime;

    @Column(name = "is_used")
    private boolean isUsed = false;
}
