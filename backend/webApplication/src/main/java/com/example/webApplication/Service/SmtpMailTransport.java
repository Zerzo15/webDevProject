package com.example.webApplication.Service;

import java.io.UnsupportedEncodingException;
import java.nio.charset.StandardCharsets;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.mail.MailException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Component;

import com.example.webApplication.Exception.EmailDeliveryException;

import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;

/**
 * Delivers emails via Spring's {@link JavaMailSender} (SMTP).
 */
@Component
@ConditionalOnProperty(name = "app.mail.provider", havingValue = "smtp")
public class SmtpMailTransport implements MailTransport {

    private final JavaMailSender mailSender;
    private final String mailFrom;

    public SmtpMailTransport(
            JavaMailSender mailSender,
            @Value("${app.mail.from:}") String mailFrom) {
        if (mailFrom == null || mailFrom.isBlank()) {
            throw new IllegalStateException("MAIL_FROM must be set when app.mail.provider=smtp");
        }
        this.mailSender = mailSender;
        this.mailFrom = mailFrom;
    }

    @Override
    public void sendHtml(String toEmail, String subject, String htmlContent) {
        try {
            MimeMessage mimeMessage = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(mimeMessage, StandardCharsets.UTF_8.name());
            helper.setText(htmlContent, true);
            helper.setTo(toEmail);
            helper.setFrom(mailFrom, "WELO");
            helper.setSubject(subject);
            mailSender.send(mimeMessage);
        } catch (MessagingException | MailException | UnsupportedEncodingException ex) {
            throw new EmailDeliveryException("Failed to send verification email. Please request a new code.", ex);
        }
    }
}
