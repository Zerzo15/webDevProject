package com.example.webApplication.Service;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Stores product images on the local filesystem under {@code app.upload.dir}.
 */
@Component
@ConditionalOnProperty(name = "app.storage.provider", havingValue = "local")
public class LocalImageBlobStore implements ImageBlobStore {

    private final Path root;

    public LocalImageBlobStore(@Value("${app.upload.dir:uploads}") String uploadDirectory) {
        this.root = Paths.get(uploadDirectory).toAbsolutePath().normalize();
        try {
            Files.createDirectories(root);
        } catch (IOException ex) {
            throw new IllegalStateException("Cannot create upload directory " + root, ex);
        }
    }

    @Override
    public String store(String objectKey, byte[] bytes, String contentType) {
        Path target = root.resolve(objectKey).normalize();
        if (!target.startsWith(root)) {
            throw new IllegalArgumentException("Invalid file name");
        }
        try {
            Files.copy(new ByteArrayInputStream(bytes), target, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException ex) {
            throw new IllegalStateException("Cannot store the uploaded image", ex);
        }
        return "/uploads/" + objectKey;
    }

    @Override
    public void deleteQuietly(String objectKey) {
        if (objectKey == null || objectKey.isBlank()) {
            return;
        }
        try {
            Path target = root.resolve(objectKey).normalize();
            if (target.startsWith(root)) {
                Files.deleteIfExists(target);
            }
        } catch (IOException ignored) {
            // A stale file must not fail the request; it can be cleaned up later.
        }
    }

    @Override
    public boolean isHealthy() {
        return Files.isDirectory(root) && Files.isWritable(root);
    }
}
