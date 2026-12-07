package com.example.webApplication.Service;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;

import com.example.webApplication.Dto.ProductImageResponse;
import com.example.webApplication.Entity.Product;
import com.example.webApplication.Entity.ProductImage;
import com.example.webApplication.Exception.InvalidCatalogRequestException;
import com.example.webApplication.Exception.ResourceNotFoundException;
import com.example.webApplication.Repository.ProductImageRepo;
import com.example.webApplication.Repository.ProductRepo;

/**
 * Stores product images on disk. The type is decided from the file bytes, not
 * from the client's content type or extension, and every name is generated.
 */
@Service
public class ImageStorageService {

    static final long MAX_IMAGE_BYTES = 2L * 1024 * 1024;
    private static final byte[] PNG_SIGNATURE = {
        (byte) 0x89, 'P', 'N', 'G', (byte) 0x0D, (byte) 0x0A, (byte) 0x1A, (byte) 0x0A
    };

    private final ProductRepo productRepo;
    private final ProductImageRepo imageRepo;
    private final Path root;

    public ImageStorageService(
            ProductRepo productRepo,
            ProductImageRepo imageRepo,
            @Value("${app.upload.dir:uploads}") String uploadDirectory) {
        this.productRepo = productRepo;
        this.imageRepo = imageRepo;
        this.root = Paths.get(uploadDirectory).toAbsolutePath().normalize();
        try {
            Files.createDirectories(root);
        } catch (IOException ex) {
            throw new IllegalStateException("Cannot create upload directory " + root, ex);
        }
    }

    @Transactional(readOnly = true)
    public List<ProductImageResponse> list(long productId) {
        requireProduct(productId);
        return imageRepo.findByProduct_IdOrderByDisplayOrderAsc(productId).stream()
            .map(this::toResponse)
            .toList();
    }

    @Transactional
    public ProductImageResponse store(long productId, MultipartFile file, String actor) {
        Product product = requireProduct(productId);

        if (file == null || file.isEmpty()) {
            throw invalid("Select an image to upload");
        }
        if (file.getSize() > MAX_IMAGE_BYTES) {
            throw invalid("Image must be 2 MB or smaller");
        }

        byte[] bytes;
        try {
            bytes = file.getBytes();
        } catch (IOException ex) {
            throw invalid("The uploaded file could not be read");
        }

        String contentType = detectContentType(bytes);
        if (contentType == null) {
            throw invalid("Only JPEG, PNG or WebP images are allowed");
        }

        String storedName = UUID.randomUUID() + extensionFor(contentType);
        Path target = root.resolve(storedName).normalize();
        if (!target.startsWith(root)) {
            throw invalid("Invalid file name");
        }

        try {
            Files.copy(new ByteArrayInputStream(bytes), target, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException ex) {
            throw new IllegalStateException("Cannot store the uploaded image", ex);
        }

        long existing = imageRepo.countByProduct_Id(productId);
        ProductImage image = new ProductImage();
        image.setProduct(product);
        image.setObjectKey(storedName);
        image.setImageUrl("/uploads/" + storedName);
        image.setOriginalFilename(sanitizeFileName(file.getOriginalFilename()));
        image.setContentType(contentType);
        image.setSizeBytes((long) bytes.length);
        image.setChecksum(sha256(bytes));
        image.setPrimary(existing == 0);
        image.setDisplayOrder((int) existing);
        image.setCreatedBy(actor);

        try {
            return toResponse(imageRepo.saveAndFlush(image));
        } catch (RuntimeException ex) {
            deleteQuietly(target);
            throw ex;
        }
    }

    @Transactional
    public void delete(long productId, long imageId) {
        ProductImage image = requireImage(productId, imageId);
        boolean wasPrimary = image.isPrimary();
        imageRepo.delete(image);
        deleteQuietly(root.resolve(image.getObjectKey()).normalize());

        if (wasPrimary) {
            List<ProductImage> remaining = imageRepo.findByProduct_IdOrderByDisplayOrderAsc(productId);
            if (!remaining.isEmpty()) {
                remaining.get(0).setPrimary(true);
                imageRepo.saveAll(remaining);
            }
        }
    }

    @Transactional
    public ProductImageResponse setPrimary(long productId, long imageId) {
        requireImage(productId, imageId);
        List<ProductImage> images = imageRepo.findByProduct_IdOrderByDisplayOrderAsc(productId);
        for (ProductImage image : images) {
            image.setPrimary(image.getId() == imageId);
        }
        imageRepo.saveAll(images);
        return images.stream()
            .filter(image -> image.getId() == imageId)
            .map(this::toResponse)
            .findFirst()
            .orElseThrow(() -> new ResourceNotFoundException("Image not found"));
    }

    @Transactional
    public List<ProductImageResponse> reorder(long productId, List<Long> imageIds) {
        requireProduct(productId);
        List<ProductImage> images = imageRepo.findByProduct_IdOrderByDisplayOrderAsc(productId);
        if (imageIds == null || imageIds.size() != images.size()) {
            throw invalid("The new order must list every image exactly once");
        }
        Map<Long, ProductImage> byId = images.stream()
            .collect(java.util.stream.Collectors.toMap(ProductImage::getId, image -> image));
        if (!byId.keySet().containsAll(imageIds)) {
            throw invalid("The new order contains an image that does not belong to this product");
        }
        for (int index = 0; index < imageIds.size(); index++) {
            byId.get(imageIds.get(index)).setDisplayOrder(index);
        }
        imageRepo.saveAll(images);
        return imageIds.stream().map(id -> toResponse(byId.get(id))).toList();
    }

    // --- validation helpers ------------------------------------------------

    /** Returns the sniffed image media type, or null when the bytes are not an image. */
    static String detectContentType(byte[] bytes) {
        if (bytes == null) {
            return null;
        }
        if (bytes.length >= 3
                && (bytes[0] & 0xFF) == 0xFF
                && (bytes[1] & 0xFF) == 0xD8
                && (bytes[2] & 0xFF) == 0xFF) {
            return "image/jpeg";
        }
        if (bytes.length >= PNG_SIGNATURE.length) {
            boolean png = true;
            for (int index = 0; index < PNG_SIGNATURE.length; index++) {
                if (bytes[index] != PNG_SIGNATURE[index]) {
                    png = false;
                    break;
                }
            }
            if (png) {
                return "image/png";
            }
        }
        if (bytes.length >= 12
                && bytes[0] == 'R' && bytes[1] == 'I' && bytes[2] == 'F' && bytes[3] == 'F'
                && bytes[8] == 'W' && bytes[9] == 'E' && bytes[10] == 'B' && bytes[11] == 'P') {
            return "image/webp";
        }
        return null;
    }

    private static String extensionFor(String contentType) {
        return switch (contentType) {
            case "image/png" -> ".png";
            case "image/webp" -> ".webp";
            default -> ".jpg";
        };
    }

    private static String sanitizeFileName(String original) {
        if (original == null || original.isBlank()) {
            return "image";
        }
        String name = Paths.get(original.replace('\\', '/')).getFileName().toString();
        name = name.replaceAll("[^A-Za-z0-9._-]", "_");
        return name.length() > 200 ? name.substring(name.length() - 200) : name;
    }

    private static String sha256(byte[] bytes) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(bytes));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 is not available", ex);
        }
    }

    private static InvalidCatalogRequestException invalid(String message) {
        return new InvalidCatalogRequestException(message, Map.of("file", message));
    }

    /**
     * Removes stored files once the surrounding transaction commits, so files
     * survive when the database change is rolled back.
     */
    public void deleteFilesAfterCommit(java.util.Collection<String> objectKeys) {
        if (objectKeys == null || objectKeys.isEmpty()) {
            return;
        }
        List<String> keys = List.copyOf(objectKeys);
        Runnable cleanup = () -> keys.forEach(key -> deleteQuietly(root.resolve(key).normalize()));
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    cleanup.run();
                }
            });
        } else {
            cleanup.run();
        }
    }

    private void deleteQuietly(Path path) {
        try {
            if (path.startsWith(root)) {
                Files.deleteIfExists(path);
            }
        } catch (IOException ignored) {
            // A stale file must not fail the request; it can be cleaned up later.
        }
    }

    private Product requireProduct(long productId) {
        return productRepo.findById(productId)
            .orElseThrow(() -> new ResourceNotFoundException("Product not found"));
    }

    private ProductImage requireImage(long productId, long imageId) {
        ProductImage image = imageRepo.findById(imageId)
            .orElseThrow(() -> new ResourceNotFoundException("Image not found"));
        if (image.getProduct() == null || image.getProduct().getId() != productId) {
            throw new ResourceNotFoundException("Image not found");
        }
        return image;
    }

    private ProductImageResponse toResponse(ProductImage image) {
        return new ProductImageResponse(
            image.getId(),
            image.getProduct().getId(),
            image.getImageUrl(),
            image.getOriginalFilename(),
            image.getContentType(),
            image.getSizeBytes(),
            image.isPrimary(),
            image.getDisplayOrder()
        );
    }
}
