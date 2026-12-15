package com.pravah.backend.config;

import com.pravah.backend.entity.Employee;
import com.pravah.backend.entity.Role;
import com.pravah.backend.repository.EmployeeRepository;
import com.pravah.backend.repository.RoleRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.List;
import java.util.Locale;

// Runs once at startup and inserts the master data the app needs:
//  - the three roles
//  - a first ADMIN employee (email from app.bootstrap.admin-email), not activated
//  - a sample employee pavan@example.com, not activated
// Every insert is skipped if the row already exists, so restarting is safe.
// No passwords are seeded: each person activates with an OTP and picks one.
@Component
public class DataSeeder implements CommandLineRunner {

    private static final Logger LOG = LoggerFactory.getLogger(DataSeeder.class);

    private final RoleRepository roleRepository;
    private final EmployeeRepository employeeRepository;
    private final String adminEmail;

    public DataSeeder(RoleRepository roleRepository, EmployeeRepository employeeRepository,
                      @Value("${app.bootstrap.admin-email}") String adminEmail) {
        this.roleRepository = roleRepository;
        this.employeeRepository = employeeRepository;
        this.adminEmail = adminEmail.trim().toLowerCase(Locale.ROOT);
    }

    @Override
    public void run(String... args) {
        createRolesIfMissing();
        createEmployeeIfMissing("ADMIN001", "Pravah", "Admin", adminEmail, "Administrator", "ROLE_ADMIN");
        createEmployeeIfMissing("EMP001", "Pavan", "User", "pavan@example.com", "Developer", "ROLE_EMPLOYEE");
    }

    private void createRolesIfMissing() {
        for (String roleName : List.of("ROLE_ADMIN", "ROLE_EMPLOYEE", "ROLE_HR")) {
            if (roleRepository.findByRoleName(roleName).isEmpty()) {
                Role role = new Role();
                role.setRoleName(roleName);
                roleRepository.save(role);
                LOG.info("SEEDER: role {} created", roleName);
            }
        }
    }

    private void createEmployeeIfMissing(String code, String firstName, String lastName,
                                         String email, String designation, String roleName) {
        if (employeeRepository.existsByEmail(email) || employeeRepository.existsByEmployeeCode(code)) {
            return;
        }
        Employee employee = new Employee();
        employee.setEmployeeCode(code);
        employee.setFirstName(firstName);
        employee.setLastName(lastName);
        employee.setEmail(email);
        employee.setDesignation(designation);
        employee.setJoiningDate(LocalDate.now());
        employee.setAssignedRole(roleName);
        employee.setActive(false); // activates later through the OTP flow
        employeeRepository.save(employee);
        LOG.info("SEEDER: employee {} ({}) created, not yet activated", email, roleName);
    }
}
