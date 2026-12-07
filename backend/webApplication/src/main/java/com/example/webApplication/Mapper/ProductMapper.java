package com.example.webApplication.Mapper;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

import org.springframework.stereotype.Component;

import com.example.webApplication.Dto.ProductResponse;
import com.example.webApplication.Dto.TagResponse;
import com.example.webApplication.Dto.VariantResponse;
import com.example.webApplication.Entity.Category;
import com.example.webApplication.Entity.Product;
import com.example.webApplication.Entity.ProductImage;
import com.example.webApplication.Entity.ProductVariant;
import com.example.webApplication.Entity.Tag;
import com.example.webApplication.Repository.ProductImageRepo;
import com.example.webApplication.Repository.ProductVariantRepo;

/** Maps products to API responses, batching variant and image lookups. */
@Component
public class ProductMapper {

    private final ProductVariantRepo variantRepo;
    private final ProductImageRepo imageRepo;

    public ProductMapper(ProductVariantRepo variantRepo, ProductImageRepo imageRepo) {
        this.variantRepo = variantRepo;
        this.imageRepo = imageRepo;
    }

    public ProductResponse toResponse(Product product) {
        return toResponses(List.of(product)).get(0);
    }

    public List<ProductResponse> toResponses(List<Product> products) {
        if (products == null || products.isEmpty()) {
            return List.of();
        }

        List<Long> productIds = products.stream().map(Product::getId).toList();
        Map<Long, List<ProductVariant>> variantsByProduct = variantRepo
            .findByProduct_IdIn(productIds).stream()
            .collect(Collectors.groupingBy(variant -> variant.getProduct().getId()));
        Map<Long, List<ProductImage>> imagesByProduct = imageRepo
            .findByProduct_IdInOrderByDisplayOrderAsc(productIds).stream()
            .collect(Collectors.groupingBy(image -> image.getProduct().getId()));

        List<ProductResponse> responses = new ArrayList<>(products.size());
        for (Product product : products) {
            responses.add(toResponse(
                product,
                variantsByProduct.getOrDefault(product.getId(), List.of()),
                imagesByProduct.getOrDefault(product.getId(), List.of())
            ));
        }
        return responses;
    }

    private ProductResponse toResponse(
            Product product,
            List<ProductVariant> variants,
            List<ProductImage> images) {
        List<VariantResponse> variantResponses = variants.stream()
            .map(variant -> new VariantResponse(
                variant.getId(),
                variant.getSize(),
                variant.getColor(),
                variant.getStockQuantity()))
            .toList();

        List<TagResponse> tagResponses = product.getTags().stream()
            .sorted(Comparator.comparing(Tag::getName, String.CASE_INSENSITIVE_ORDER))
            .map(tag -> new TagResponse(tag.getId(), tag.getName(), tag.getSlug()))
            .toList();

        String primaryImageUrl = images.stream()
            .filter(ProductImage::isPrimary)
            .map(ProductImage::getImageUrl)
            .filter(Objects::nonNull)
            .findFirst()
            .orElseGet(() -> images.stream()
                .map(ProductImage::getImageUrl)
                .filter(Objects::nonNull)
                .findFirst()
                .orElse(null));

        Category category = product.getCategory();

        return new ProductResponse(
            product.getId(),
            product.getName(),
            product.getSlug(),
            product.getDescription(),
            product.getBrand(),
            product.getMaterial(),
            product.getBasePrice(),
            product.getWeightGrams(),
            category == null ? null : category.getId(),
            category == null ? null : category.getName(),
            product.isActive(),
            variantResponses,
            tagResponses,
            primaryImageUrl,
            product.getCreatedAt(),
            product.getCreatedBy(),
            product.getUpdatedAt(),
            product.getUpdatedBy(),
            product.getDeletedAt(),
            product.getDeletedBy()
        );
    }
}
