package com.pravah.backend.exception;

// No employee matches the given email. GlobalExceptionHandler -> 404 Not Found.
public class EmployeeNotFoundException extends RuntimeException {
    public EmployeeNotFoundException(String message) {
        super(message);
    }
}
