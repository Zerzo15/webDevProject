package com.example.webApplication.Service;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import com.example.webApplication.Exception.EmailDeliveryException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * Delivers emails over HTTPS (port 443) to a webhook relay such as a Google Apps Script Web App.
 * Used in environments like Railway where outbound SMTP ports (25/465/587) are blocked.
 */
@Component
@ConditionalOnProperty(name = "app.mail.provider", havingValue = "webhook")
public class WebhookMailTransport implements MailTransport {

    private final URI webhookUri;
    private final String webhookSecret;
    private final HttpClient httpClient;
    private final ObjectMapper objectMapper;

    @Autowired
    public WebhookMailTransport(
            @Value("${app.mail.webhook-url:}") String webhookUrl,
            @Value("${app.mail.webhook-secret:}") String webhookSecret) {
        this(
            webhookUrl,
            webhookSecret,
            HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(10))
                .followRedirects(HttpClient.Redirect.NORMAL)
                .build(),
            new ObjectMapper()
        );
    }

    WebhookMailTransport(
            String webhookUrl,
            String webhookSecret,
            HttpClient httpClient,
            ObjectMapper objectMapper) {
        if (webhookUrl == null || webhookUrl.isBlank()) {
            throw new IllegalStateException("MAIL_WEBHOOK_URL must be set when app.mail.provider=webhook");
        }
        if (webhookSecret == null || webhookSecret.isBlank()) {
            throw new IllegalStateException("MAIL_WEBHOOK_SECRET must be set when app.mail.provider=webhook");
        }
        this.webhookUri = URI.create(webhookUrl.trim());
        this.webhookSecret = webhookSecret;
        this.httpClient = httpClient;
        this.objectMapper = objectMapper;
    }

    @Override
    public void sendHtml(String toEmail, String subject, String htmlContent) {
        try {
            String payload = objectMapper.writeValueAsString(Map.of(
                "secret", webhookSecret,
                "to", toEmail,
                "subject", subject,
                "html", htmlContent,
                "senderName", "WELO"
            ));

            HttpRequest request = HttpRequest.newBuilder(webhookUri)
                .timeout(Duration.ofSeconds(20))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(payload))
                .build();

            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                throw new EmailDeliveryException(
                    "Mail webhook returned HTTP " + response.statusCode() + ": " + response.body()
                );
            }

            if (response.body() != null && !response.body().isBlank()) {
                JsonNode json = objectMapper.readTree(response.body());
                String status = json.path("status").asString("");
                if (!"ok".equalsIgnoreCase(status) && !"success".equalsIgnoreCase(status)) {
                    throw new EmailDeliveryException(
                        "Mail webhook rejected delivery: " + response.body()
                    );
                }
            }
        } catch (EmailDeliveryException ex) {
            throw ex;
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new EmailDeliveryException("Interrupted while sending verification email.", ex);
        } catch (IOException ex) {
            throw new EmailDeliveryException("Failed to reach mail webhook.", ex);
        }
    }
}
