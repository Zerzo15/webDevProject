package com.example.webApplication.Service;

/**
 * Abstraction for storing and deleting product image blobs (local disk or cloud object storage).
 */
public interface ImageBlobStore {

    /**
     * Stores the image bytes under {@code objectKey} and returns the public URL to serve it.
     */
    String store(String objectKey, byte[] bytes, String contentType);

    /**
     * Best-effort deletion of {@code objectKey}; must not throw on missing objects or transient errors.
     */
    void deleteQuietly(String objectKey);

    /**
     * Probes whether the underlying storage backend is reachable and writable.
     */
    default boolean isHealthy() {
        return true;
    }
}
