package com.pravah.backend.repository;

import com.pravah.backend.entity.EmployeeOtp;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface EmployeeOtpRepository extends JpaRepository<EmployeeOtp, Long> {

    // Finds the OTP the employee typed, only if it is unused and not expired.
    //
    // PESSIMISTIC_WRITE adds "FOR UPDATE" to the SQL: the row stays locked until
    // our transaction ends. If the same OTP is submitted twice at the same time,
    // the second request waits; when it continues, PostgreSQL re-checks the row,
    // sees is_used = true and returns nothing -> "Invalid or expired OTP".
    // So one OTP can activate an account only once.
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select o from EmployeeOtp o "
            + "where o.employee.empId = :empId and o.otpCode = :otpCode "
            + "and o.isUsed = false and o.expiryTime > :now")
    Optional<EmployeeOtp> findUsableOtpForUpdate(@Param("empId") Long empId,
                                                 @Param("otpCode") String otpCode,
                                                 @Param("now") LocalDateTime now);

    // All OTPs of an employee that were not used yet (used to cancel old ones
    // when a new OTP is sent, so only the latest OTP works).
    @Query("select o from EmployeeOtp o where o.employee.empId = :empId and o.isUsed = false")
    List<EmployeeOtp> findUnusedOtps(@Param("empId") Long empId);

    // Wrong OTP typed: add 1 to the counter of the employee's open OTPs.
    // Done as one UPDATE in the database ("x = x + 1"), not read-then-write in
    // Java, so two wrong guesses at the same moment are both counted.
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update EmployeeOtp o set o.failedAttempts = o.failedAttempts + 1 "
            + "where o.employee.empId = :empId and o.isUsed = false")
    int incrementFailedAttempts(@Param("empId") Long empId);

    // Cancels open OTPs that reached the attempt limit.
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update EmployeeOtp o set o.isUsed = true "
            + "where o.employee.empId = :empId and o.isUsed = false and o.failedAttempts >= :maxAttempts")
    int cancelOtpsWithTooManyFailures(@Param("empId") Long empId, @Param("maxAttempts") int maxAttempts);
}
