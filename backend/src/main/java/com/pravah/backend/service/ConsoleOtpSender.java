package com.pravah.backend.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

// Development OtpSender: writes the OTP to the application log instead of
// sending an email/SMS. Replace with a real sender (e.g. an email service)
// by adding another OtpSender implementation.
@Service
public class ConsoleOtpSender implements OtpSender {

    private static final Logger LOG = LoggerFactory.getLogger(ConsoleOtpSender.class);

    @Override
    public void sendOtp(String recipient, String otp) {
        LOG.info("[MOCK OTP SERVICE] OTP for {} is {} (valid 10 minutes)", recipient, otp);
    }
}
