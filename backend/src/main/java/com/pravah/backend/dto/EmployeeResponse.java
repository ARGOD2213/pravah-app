package com.pravah.backend.dto;

import com.pravah.backend.entity.Employee;
import lombok.Data;

import java.time.LocalDate;

// What the API returns for an employee. A separate class from the entity so
// the JSON never changes by accident when a column is added to the table.
@Data
public class EmployeeResponse {
    private Long empId;
    private String employeeCode;
    private String firstName;
    private String lastName;
    private String email;
    private String mobileNumber;
    private String designation;
    private String department;
    private LocalDate joiningDate;
    private boolean active;
    private String role;

    public static EmployeeResponse from(Employee employee) {
        EmployeeResponse response = new EmployeeResponse();
        response.setEmpId(employee.getEmpId());
        response.setEmployeeCode(employee.getEmployeeCode());
        response.setFirstName(employee.getFirstName());
        response.setLastName(employee.getLastName());
        response.setEmail(employee.getEmail());
        response.setMobileNumber(employee.getMobileNumber());
        response.setDesignation(employee.getDesignation());
        response.setDepartment(employee.getDepartment());
        response.setJoiningDate(employee.getJoiningDate());
        response.setActive(employee.isActive());
        response.setRole(employee.getAssignedRole() == null ? "ROLE_EMPLOYEE" : employee.getAssignedRole());
        return response;
    }
}
