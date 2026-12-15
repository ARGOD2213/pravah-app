package com.pravah.backend.exception;

// The OTP is wrong, already used or expired. GlobalExceptionHandler -> 400 Bad Request.
public class InvalidOtpException extends RuntimeException {
    public InvalidOtpException(String message) {
        super(message);
    }
}
