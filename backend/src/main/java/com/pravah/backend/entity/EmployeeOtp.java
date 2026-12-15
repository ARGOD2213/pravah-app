package com.pravah.backend.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import java.time.LocalDateTime;

// One row per OTP sent for account activation.
// An OTP can be used once (is_used) and only until expiry_time.
@Entity
// The index on emp_id: every OTP query filters by employee, and PostgreSQL does
// not index foreign key columns automatically.
@Table(name = "pt_employee_otp", indexes = @Index(name = "idx_employee_otp_emp_id", columnList = "emp_id"))
@Getter
@Setter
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

    // Wrong guesses against this OTP. After MAX_FAILED_ATTEMPTS the OTP is
    // cancelled (see ActivationService), so a 6-digit code cannot be brute-forced.
    // "default 0" lets Hibernate add the column to an existing table safely.
    @Column(name = "failed_attempts", nullable = false, columnDefinition = "integer not null default 0")
    private int failedAttempts = 0;
}
