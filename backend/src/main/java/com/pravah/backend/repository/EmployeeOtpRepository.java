package com.pravah.backend.repository;

import com.pravah.backend.entity.EmployeeOtp;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface EmployeeOtpRepository extends JpaRepository<EmployeeOtp, Long> {
}
