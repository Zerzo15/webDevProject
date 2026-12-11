package com.example.webApplication.Controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import com.example.webApplication.Dto.ProductImageResponse;
import com.example.webApplication.Dto.ReorderImagesRequest;
import com.example.webApplication.Service.ImageStorageService;

/** Product image listing (public) and write operations (ADMIN only). */
@RestController
@RequestMapping("/api/products/{productId}/images")
public class ProductImageController {

    private final ImageStorageService imageStorageService;

    public ProductImageController(ImageStorageService imageStorageService) {
        this.imageStorageService = imageStorageService;
    }

    /** Public read: the shop detail page shows the same gallery to every visitor. */
    @GetMapping
    public ResponseEntity<List<ProductImageResponse>> list(@PathVariable long productId) {
        return ResponseEntity.ok(imageStorageService.list(productId));
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ProductImageResponse> upload(
            @PathVariable long productId,
            @RequestPart("file") MultipartFile file,
            Authentication authentication) {
        String actor = authentication == null || authentication.getName() == null
            ? "system"
            : authentication.getName();
        return ResponseEntity.status(HttpStatus.CREATED)
            .body(imageStorageService.store(productId, file, actor));
    }

    @DeleteMapping("/{imageId}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Void> delete(
            @PathVariable long productId,
            @PathVariable long imageId) {
        imageStorageService.delete(productId, imageId);
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/{imageId}/primary")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ProductImageResponse> setPrimary(
            @PathVariable long productId,
            @PathVariable long imageId) {
        return ResponseEntity.ok(imageStorageService.setPrimary(productId, imageId));
    }

    @PutMapping("/order")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<List<ProductImageResponse>> reorder(
            @PathVariable long productId,
            @RequestBody(required = false) ReorderImagesRequest request) {
        List<Long> imageIds = request == null ? null : request.imageIds();
        return ResponseEntity.ok(imageStorageService.reorder(productId, imageIds));
    }
}
