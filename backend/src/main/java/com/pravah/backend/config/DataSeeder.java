package com.pravah.backend.config;

import com.pravah.backend.entity.Employee;
import com.pravah.backend.entity.Role;
import com.pravah.backend.repository.EmployeeRepository;
import com.pravah.backend.repository.RoleRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.Arrays;

@Component
public class DataSeeder implements CommandLineRunner {

    private final RoleRepository roleRepository;
    private final EmployeeRepository employeeRepository;

    public DataSeeder(RoleRepository roleRepository, EmployeeRepository employeeRepository) {
        this.roleRepository = roleRepository;
        this.employeeRepository = employeeRepository;
    }

    @Override
    public void run(String... args) throws Exception {
        // 1. Create Roles if they don't exist
        if (roleRepository.count() == 0) {
            Role adminRole = new Role();
            adminRole.setRoleName("ROLE_ADMIN");

            Role employeeRole = new Role();
            employeeRole.setRoleName("ROLE_EMPLOYEE");

            Role hrRole = new Role();
            hrRole.setRoleName("ROLE_HR");

            roleRepository.saveAll(Arrays.asList(adminRole, employeeRole, hrRole));
            System.out.println("SEEDER: Roles Created");
        }

        // 2. Create a Test Employee (Unactivated) if none exist
        if (employeeRepository.count() == 0) {
            Employee emp = new Employee();
            emp.setFirstName("Pavan");
            emp.setLastName("User");
            emp.setEmail("pavan@example.com"); // Use this to test OTP
            emp.setDesignation("Developer");
            emp.setEmployeeCode("EMP001");
            emp.setJoiningDate(LocalDate.now());
            emp.setActive(false); // Valid for activation

            employeeRepository.save(emp);
            System.out.println("SEEDER: Test Employee Created (pavan@example.com)");
        }
    }
}
