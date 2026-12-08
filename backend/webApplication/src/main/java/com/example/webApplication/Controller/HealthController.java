package com.example.webApplication.Controller;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Map;

import javax.sql.DataSource;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.example.webApplication.Service.ImageBlobStore;

@RestController
@RequestMapping("/api/health")
public class HealthController {
    private static final Logger log = LoggerFactory.getLogger(HealthController.class);

    private final DataSource dataSource;
    private final ObjectProvider<ImageBlobStore> blobStoreProvider;

    public HealthController(DataSource dataSource, ObjectProvider<ImageBlobStore> blobStoreProvider) {
        this.dataSource = dataSource;
        this.blobStoreProvider = blobStoreProvider;
    }

    @GetMapping
    public ResponseEntity<Map<String, String>> health() {
        boolean dbUp = false;
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement("SELECT 1");
             ResultSet resultSet = statement.executeQuery()) {
            dbUp = resultSet.next();
        } catch (SQLException ex) {
            log.warn("Health check database probe failed: {}", ex.getMessage());
        }

        ImageBlobStore blobStore = blobStoreProvider.getIfAvailable();
        boolean storageUp = blobStore == null || blobStore.isHealthy();
        if (!storageUp) {
            log.warn("Health check storage probe failed");
        }

        boolean allUp = dbUp && storageUp;
        return ResponseEntity.status(allUp ? HttpStatus.OK : HttpStatus.SERVICE_UNAVAILABLE)
            .body(Map.of(
                "status", allUp ? "UP" : "DOWN",
                "database", dbUp ? "UP" : "DOWN",
                "storage", storageUp ? "UP" : "DOWN"
            ));
    }
}
