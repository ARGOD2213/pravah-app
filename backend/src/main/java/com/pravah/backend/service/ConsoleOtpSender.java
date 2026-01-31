package com.pravah.backend.service;

import org.springframework.stereotype.Service;

@Service
public class ConsoleOtpSender implements OtpSender {
    @Override
    public void sendOtp(String recipient, String otp) {
        // In a real app, this would call an SMS/Email API
        System.out.println("==================================================");
        System.out.println(" [MOCK OTP SERVICE] ");
        System.out.println(" Recipient: " + recipient);
        System.out.println(" OTP:       " + otp);
        System.out.println("==================================================");
    }
}
