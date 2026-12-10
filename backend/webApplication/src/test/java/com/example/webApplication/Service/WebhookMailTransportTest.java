package com.example.webApplication.Service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import com.example.webApplication.Exception.EmailDeliveryException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;

class WebhookMailTransportTest {

    private HttpServer server;

    @AfterEach
    void tearDown() {
        if (server != null) {
            server.stop(0);
        }
    }

    @Test
    void constructorRequiresUrlAndSecret() {
        assertThatThrownBy(() -> new WebhookMailTransport("", "secret"))
            .isInstanceOf(IllegalStateException.class)
            .hasMessageContaining("MAIL_WEBHOOK_URL");

        assertThatThrownBy(() -> new WebhookMailTransport("https://example.com/hook", " "))
            .isInstanceOf(IllegalStateException.class)
            .hasMessageContaining("MAIL_WEBHOOK_SECRET");
    }

    @Test
    void sendsJsonPayloadAndFollowsAppsScriptRedirect() throws Exception {
        AtomicReference<String> receivedBody = new AtomicReference<>();
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        int port = server.getAddress().getPort();

        server.createContext("/exec", exchange -> {
            receivedBody.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            exchange.getResponseHeaders().add("Location", "http://127.0.0.1:" + port + "/result");
            exchange.sendResponseHeaders(302, -1);
            exchange.close();
        });
        server.createContext("/result", exchange -> {
            byte[] body = "{\"status\":\"ok\"}".getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(200, body.length);
            try (OutputStream out = exchange.getResponseBody()) {
                out.write(body);
            }
        });
        server.start();

        WebhookMailTransport transport = new WebhookMailTransport(
            "http://127.0.0.1:" + port + "/exec",
            "top-secret"
        );
        transport.sendHtml("user@example.com", "Verify OTP", "<p>123456</p>");

        JsonNode json = new ObjectMapper().readTree(receivedBody.get());
        assertThat(json.path("secret").asString()).isEqualTo("top-secret");
        assertThat(json.path("to").asString()).isEqualTo("user@example.com");
        assertThat(json.path("subject").asString()).isEqualTo("Verify OTP");
        assertThat(json.path("html").asString()).isEqualTo("<p>123456</p>");
        assertThat(json.path("senderName").asString()).isEqualTo("WELO");
    }

    @Test
    void throwsEmailDeliveryExceptionWhenWebhookReturnsErrorStatus() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        int port = server.getAddress().getPort();

        server.createContext("/exec", exchange -> {
            byte[] body = "{\"status\":\"error\",\"message\":\"Unauthorized\"}".getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(200, body.length);
            try (OutputStream out = exchange.getResponseBody()) {
                out.write(body);
            }
        });
        server.start();

        WebhookMailTransport transport = new WebhookMailTransport(
            "http://127.0.0.1:" + port + "/exec",
            "wrong-secret"
        );

        assertThatThrownBy(() -> transport.sendHtml("user@example.com", "Subject", "<p>Body</p>"))
            .isInstanceOf(EmailDeliveryException.class)
            .hasMessageContaining("rejected delivery");
    }

    @Test
    void throwsEmailDeliveryExceptionOnNon2xxResponse() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        int port = server.getAddress().getPort();

        server.createContext("/exec", exchange -> {
            byte[] body = "Server Error".getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(500, body.length);
            try (OutputStream out = exchange.getResponseBody()) {
                out.write(body);
            }
        });
        server.start();

        WebhookMailTransport transport = new WebhookMailTransport(
            "http://127.0.0.1:" + port + "/exec",
            "secret"
        );

        assertThatThrownBy(() -> transport.sendHtml("user@example.com", "Subject", "<p>Body</p>"))
            .isInstanceOf(EmailDeliveryException.class)
            .hasMessageContaining("HTTP 500");
    }
}
