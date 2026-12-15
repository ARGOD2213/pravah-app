package com.pravah.backend.exception;

// A unique value is already taken (employee email or code, an activated account).
// GlobalExceptionHandler -> 409 Conflict.
public class AlreadyExistsException extends RuntimeException {
    public AlreadyExistsException(String message) {
        super(message);
    }
}
