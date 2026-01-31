package com.pravah.backend.service;

public interface OtpSender {
    void sendOtp(String recipient, String otp);
}
