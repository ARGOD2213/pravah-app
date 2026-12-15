package com.pravah.backend;

import com.pravah.backend.service.OtpSender;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

// Test-only OtpSender: remembers the last OTP sent to each email.
public class CapturingOtpSender implements OtpSender {

    private final Map<String, String> lastOtpByEmail = new ConcurrentHashMap<>();

    @Override
    public void sendOtp(String recipient, String otp) {
        lastOtpByEmail.put(recipient, otp);
    }

    public String lastOtpFor(String email) {
        return lastOtpByEmail.get(email);
    }
}
