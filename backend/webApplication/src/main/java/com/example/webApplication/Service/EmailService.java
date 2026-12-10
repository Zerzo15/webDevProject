package com.example.webApplication.Service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import com.example.webApplication.Exception.EmailDeliveryException;

/**
 * Only place that talks to the mail transport. OtpService hands it an email and
 * a raw code; this class turns that into a message and delegates delivery.
 */
@Service
public class EmailService {

    private static final Logger logger = LoggerFactory.getLogger(EmailService.class);

    private final MailTransport mailTransport;

    public EmailService(MailTransport mailTransport) {
        this.mailTransport = mailTransport;
    }

    public void sendVerificationEmail(String toEmail, String otpCode, int expiryMinutes) {
        String subject = "Verify your email for WELO account";
        String htmlContent = "<h1>Welcome to WELO!</h1>" +
            "<p>Thank you for registering. Please use the following code to verify your email address:</p>" +
            "<h2><strong>" + otpCode + "</strong></h2>" +
            "<p>This code will expire in " + expiryMinutes + " minutes.</p>" +
            "<p>If you did not register, please ignore this email.</p>";

        try {
            mailTransport.sendHtml(toEmail, subject, htmlContent);
            logger.info("Verification email sent to {}", toEmail);
        } catch (EmailDeliveryException ex) {
            logger.error("Failed to send verification email to {}: {}", toEmail, ex.getMessage());
            throw ex;
        }
    }
}
