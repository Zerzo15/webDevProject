package com.example.webApplication.Service;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Stores product images in a public Supabase Storage bucket via the Storage REST API.
 */
@Component
@ConditionalOnProperty(name = "app.storage.provider", havingValue = "supabase")
public class SupabaseImageBlobStore implements ImageBlobStore {

    private final HttpClient httpClient;
    private final String baseUrl;
    private final String serviceRoleKey;
    private final String bucket;

    public SupabaseImageBlobStore(
            @Value("${supabase.url}") String supabaseUrl,
            @Value("${supabase.service-role-key}") String serviceRoleKey,
            @Value("${supabase.storage.bucket:product-images}") String bucket) {
        if (supabaseUrl == null || supabaseUrl.isBlank()) {
            throw new IllegalStateException("SUPABASE_URL must be set when app.storage.provider=supabase");
        }
        if (serviceRoleKey == null || serviceRoleKey.isBlank()) {
            throw new IllegalStateException("SUPABASE_SERVICE_ROLE_KEY must be set when app.storage.provider=supabase");
        }
        this.baseUrl = supabaseUrl.endsWith("/")
            ? supabaseUrl.substring(0, supabaseUrl.length() - 1)
            : supabaseUrl;
        this.serviceRoleKey = serviceRoleKey;
        this.bucket = bucket;
        this.httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .build();
    }

    @Override
    public String store(String objectKey, byte[] bytes, String contentType) {
        URI uploadUri = URI.create(baseUrl + "/storage/v1/object/" + bucket + "/" + objectKey);
        HttpRequest request = HttpRequest.newBuilder(uploadUri)
            .timeout(Duration.ofSeconds(30))
            .header("Authorization", "Bearer " + serviceRoleKey)
            .header("apikey", serviceRoleKey)
            .header("Content-Type", contentType)
            .header("x-upsert", "true")
            .POST(HttpRequest.BodyPublishers.ofByteArray(bytes))
            .build();

        try {
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                throw new IllegalStateException(
                    "Supabase Storage upload failed (" + response.statusCode() + "): " + response.body()
                );
            }
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted while uploading image to Supabase Storage", ex);
        } catch (IOException ex) {
            throw new IllegalStateException("Cannot upload image to Supabase Storage", ex);
        }

        return baseUrl + "/storage/v1/object/public/" + bucket + "/" + objectKey;
    }

    @Override
    public void deleteQuietly(String objectKey) {
        if (objectKey == null || objectKey.isBlank()) {
            return;
        }
        URI deleteUri = URI.create(baseUrl + "/storage/v1/object/" + bucket + "/" + objectKey);
        HttpRequest request = HttpRequest.newBuilder(deleteUri)
            .timeout(Duration.ofSeconds(15))
            .header("Authorization", "Bearer " + serviceRoleKey)
            .header("apikey", serviceRoleKey)
            .DELETE()
            .build();

        try {
            httpClient.send(request, HttpResponse.BodyHandlers.discarding());
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
        } catch (IOException ignored) {
            // A stale object must not fail the request; it can be cleaned up later.
        }
    }

    @Override
    public boolean isHealthy() {
        URI bucketUri = URI.create(baseUrl + "/storage/v1/bucket/" + bucket);
        HttpRequest request = HttpRequest.newBuilder(bucketUri)
            .timeout(Duration.ofSeconds(5))
            .header("Authorization", "Bearer " + serviceRoleKey)
            .header("apikey", serviceRoleKey)
            .GET()
            .build();

        try {
            HttpResponse<Void> response = httpClient.send(request, HttpResponse.BodyHandlers.discarding());
            return response.statusCode() >= 200 && response.statusCode() < 300;
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            return false;
        } catch (IOException ex) {
            return false;
        }
    }
}
