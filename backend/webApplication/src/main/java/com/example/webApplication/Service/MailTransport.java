package com.example.webApplication.Service;

/**
 * Abstraction for delivering transactional HTML emails (e.g., local SMTP or HTTPS webhook relay).
 */
public interface MailTransport {

    /**
     * Sends an HTML email to {@code toEmail}. Implementations should throw
     * {@link com.example.webApplication.Exception.EmailDeliveryException} on failure.
     */
    void sendHtml(String toEmail, String subject, String htmlContent);
}
