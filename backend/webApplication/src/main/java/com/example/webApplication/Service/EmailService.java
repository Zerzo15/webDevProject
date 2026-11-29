package com.example.webApplication.Service;

import java.io.UnsupportedEncodingException;
import java.nio.charset.StandardCharsets;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;

import com.example.webApplication.Exception.EmailDeliveryException;

import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;

/**
 * Only place that talks to the mail server. OtpService hands it an email and a
 * raw code, this class turns that into a message and sends it.
 */
@Service
public class EmailService {

    private static final Logger logger = LoggerFactory.getLogger(EmailService.class);

    private final JavaMailSender mailSender;
    private final String mailFrom;

    public EmailService(
            JavaMailSender mailSender,
            @Value("${app.mail.from}") String mailFrom) {
        this.mailSender = mailSender;
        this.mailFrom = mailFrom;
    }

    public void sendVerificationEmail(String toEmail, String otpCode, int expiryMinutes) {
        try {
            MimeMessage mimeMessage = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(mimeMessage, StandardCharsets.UTF_8.name());

            String subject = "Verify your email for WELO account";
            String htmlContent = "<h1>Welcome to WELO!</h1>" +
                "<p>Thank you for registering. Please use the following code to verify your email address:</p>" +
                "<h2><strong>" + otpCode + "</strong></h2>" +
                "<p>This code will expire in " + expiryMinutes + " minutes.</p>" +
                "<p>If you did not register, please ignore this email.</p>";

            helper.setText(htmlContent, true);
            helper.setTo(toEmail);
            helper.setFrom(mailFrom, "WELO");
            helper.setSubject(subject);

            mailSender.send(mimeMessage);
            logger.info("Verification email sent to {}", toEmail);
        } catch (MessagingException | MailException | UnsupportedEncodingException e) {
            logger.error("Failed to send verification email to {}: {}", toEmail, e.getMessage());
            throw new EmailDeliveryException("Failed to send verification email. Please request a new code.", e);
        }
    }
}
