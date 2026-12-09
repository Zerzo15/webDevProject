package com.example.webApplication.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Comparator;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.webApplication.Dto.ProductRequest;
import com.example.webApplication.Dto.ProductResponse;
import com.example.webApplication.Dto.TagResponse;
import com.example.webApplication.Dto.VariantResponse;
import com.example.webApplication.Dto.VariantRequest;
import com.example.webApplication.Entity.Category;
import com.example.webApplication.Entity.Product;
import com.example.webApplication.Entity.ProductImage;
import com.example.webApplication.Entity.ProductVariant;
import com.example.webApplication.Entity.Tag;
import com.example.webApplication.Exception.CatalogConflictException;
import com.example.webApplication.Exception.InvalidCatalogRequestException;
import com.example.webApplication.Exception.ResourceNotFoundException;
import com.example.webApplication.Repository.CategoryRepo;
import com.example.webApplication.Repository.ProductImageRepo;
import com.example.webApplication.Repository.ProductRepo;
import com.example.webApplication.Repository.ProductVariantRepo;
import com.example.webApplication.Repository.TagRepo;

/**
 * Product writes: nested variants, many-to-many tags, soft delete and purge.
 * Variant stock is only ever changed through InventoryService.
 */
@Service
public class ProductService {

    private static final Pattern SLUG_PATTERN = Pattern.compile("^[a-z0-9]+(?:-[a-z0-9]+)*$");
    private static final Pattern HTML_TAG_PATTERN = Pattern.compile("<!--.*?-->|</?[A-Za-z][^>]*>", Pattern.DOTALL);
    private static final int MAX_NAME_LENGTH = 150;
    private static final int MAX_SLUG_LENGTH = 180;
    private static final int MAX_DESCRIPTION_LENGTH = 5000;
    private static final int MAX_SHORT_TEXT = 100;

    private final ProductRepo productRepo;
    private final ProductVariantRepo variantRepo;
    private final CategoryRepo categoryRepo;
    private final TagRepo tagRepo;
    private final ProductImageRepo imageRepo;
    private final ImageStorageService imageStorageService;
    private final InventoryService inventoryService;

    public ProductService(
            ProductRepo productRepo,
            ProductVariantRepo variantRepo,
            CategoryRepo categoryRepo,
            TagRepo tagRepo,
            ProductImageRepo imageRepo,
            ImageStorageService imageStorageService,
            InventoryService inventoryService) {
        this.productRepo = productRepo;
        this.variantRepo = variantRepo;
        this.categoryRepo = categoryRepo;
        this.tagRepo = tagRepo;
        this.imageRepo = imageRepo;
        this.imageStorageService = imageStorageService;
        this.inventoryService = inventoryService;
    }

    @Transactional(readOnly = true)
    public ProductResponse get(Long id) {
        return toResponse(activeProduct(id));
    }

    @Transactional
    public ProductResponse create(ProductRequest request, String actor) {
        Draft draft = validate(request, null, Set.of());
        Product product = new Product();
        applyDraft(product, draft);
        product.setCreatedBy(actor);
        Product saved = productRepo.saveAndFlush(product);
        createVariants(saved, draft.variants());
        return toResponse(saved);
    }

    @Transactional
    public ProductResponse update(Long id, ProductRequest request) {
        Product product = activeProduct(id);
        List<ProductVariant> existing = variantRepo.findByProduct_IdOrderBySizeAscColorAsc(id);
        Set<Long> existingIds = existing.stream()
            .map(ProductVariant::getId)
            .collect(Collectors.toSet());

        Draft draft = validate(request, id, existingIds);
        applyDraft(product, draft);
        productRepo.saveAndFlush(product);

        Map<Long, ProductVariant> byId = existing.stream()
            .collect(Collectors.toMap(ProductVariant::getId, variant -> variant));
        Set<Long> kept = new HashSet<>();

        for (VariantRequest variantRequest : draft.variants()) {
            if (variantRequest.id() == null) {
                createVariant(product, variantRequest);
                continue;
            }
            ProductVariant variant = byId.get(variantRequest.id());
            variant.setSize(variantRequest.size().trim());
            variant.setColor(variantRequest.color().trim());
            kept.add(variant.getId());
        }

        List<ProductVariant> removed = existing.stream()
            .filter(variant -> !kept.contains(variant.getId()))
            .toList();
        if (!removed.isEmpty()) {
            try {
                variantRepo.deleteAll(removed);
                variantRepo.flush();
            } catch (DataIntegrityViolationException ex) {
                throw new CatalogConflictException(
                    "Cannot remove a variant that carts or orders still reference");
            }
        }

        return toResponse(product);
    }

    @Transactional
    public void softDelete(Long id, String actor) {
        Product product = activeProduct(id);
        product.softDelete(actor == null || actor.isBlank() ? "system" : actor);
        productRepo.save(product);
    }

    @Transactional
    public void restore(Long id) {
        if (productRepo.findDeletedById(id).isEmpty()) {
            throw new ResourceNotFoundException("Deleted product not found");
        }
        if (productRepo.restoreDeletedById(id) != 1) {
            throw new CatalogConflictException("Product could not be restored");
        }
    }

    @Transactional
    public void purge(Long id) {
        if (productRepo.findDeletedById(id).isEmpty()) {
            throw new ResourceNotFoundException("Deleted product not found");
        }
        List<String> objectKeys = imageRepo.findByProduct_IdOrderByDisplayOrderAsc(id).stream()
            .map(ProductImage::getObjectKey)
            .filter(Objects::nonNull)
            .toList();
        try {
            if (productRepo.hardDeleteById(id) != 1) {
                throw new ResourceNotFoundException("Deleted product not found");
            }
            imageStorageService.deleteFilesAfterCommit(objectKeys);
        } catch (DataIntegrityViolationException ex) {
            throw new CatalogConflictException(
                "Cannot permanently delete a product that orders still reference");
        }
    }

    // --- validation --------------------------------------------------------

    private Draft validate(ProductRequest request, Long currentProductId, Set<Long> existingVariantIds) {
        Map<String, String> errors = new LinkedHashMap<>();

        String name = trimToNull(request == null ? null : request.name());
        if (name == null) {
            errors.put("name", "Product name is required");
        } else if (name.length() > MAX_NAME_LENGTH) {
            errors.put("name", "Product name must be at most " + MAX_NAME_LENGTH + " characters");
        }

        String rawSlug = trimToNull(request == null ? null : request.slug());
        String slug = rawSlug == null ? CategoryService.slugify(name) : rawSlug.toLowerCase(Locale.ROOT);
        if (slug == null || slug.length() > MAX_SLUG_LENGTH
                || !SLUG_PATTERN.matcher(slug).matches()) {
            errors.put("slug", "Slug must use lowercase letters, digits and single hyphens");
        }

        BigDecimal basePrice = request == null ? null : request.basePrice();
        if (basePrice == null || basePrice.signum() < 0) {
            errors.put("basePrice", "Base price is required and must not be negative");
        }

        int weightGrams = request == null || request.weightGrams() == null
            ? 0
            : request.weightGrams();
        if (weightGrams < 0) {
            errors.put("weightGrams", "Weight must not be negative");
        }

        String description = stripHtml(request == null ? null : request.description());
        if (description != null && description.length() > MAX_DESCRIPTION_LENGTH) {
            errors.put("description", "Description is too long");
        }

        String brand = trimToNull(request == null ? null : request.brand());
        String material = trimToNull(request == null ? null : request.material());
        if (brand != null && brand.length() > MAX_SHORT_TEXT) {
            errors.put("brand", "Brand must be at most " + MAX_SHORT_TEXT + " characters");
        }
        if (material != null && material.length() > MAX_SHORT_TEXT) {
            errors.put("material", "Material must be at most " + MAX_SHORT_TEXT + " characters");
        }

        Category category = null;
        Long categoryId = request == null ? null : request.categoryId();
        if (categoryId != null) {
            category = categoryRepo.findById(categoryId).orElse(null);
            if (category == null) {
                errors.put("categoryId", "Category does not exist");
            }
        }

        List<Tag> tags = List.of();
        if (request != null && request.tagIds() != null && !request.tagIds().isEmpty()) {
            Set<Long> uniqueTagIds = new HashSet<>();
            for (Long tagId : request.tagIds()) {
                if (tagId != null) {
                    uniqueTagIds.add(tagId);
                }
            }
            List<Tag> found = tagRepo.findAllById(uniqueTagIds);
            if (found.size() != uniqueTagIds.size()) {
                errors.put("tagIds", "One or more tags do not exist");
            }
            tags = found;
        }

        List<VariantRequest> variants = request == null || request.variants() == null
            ? List.of()
            : request.variants();
        if (variants.isEmpty()) {
            errors.put("variants", "A product needs at least one variant");
        }

        List<VariantRequest> normalizedVariants = new ArrayList<>();
        Set<String> seenCombinations = new HashSet<>();
        for (int index = 0; index < variants.size(); index++) {
            VariantRequest variant = variants.get(index);
            String field = "variants[" + index + "]";
            if (variant == null) {
                errors.put(field, "Variant is missing");
                continue;
            }
            String size = trimToNull(variant.size());
            String color = trimToNull(variant.color());
            if (size == null) {
                errors.put(field + ".size", "Size is required");
            }
            if (color == null) {
                errors.put(field + ".color", "Color is required");
            }
            int stock = variant.stockQuantity() == null ? 0 : variant.stockQuantity();
            if (stock < 0) {
                errors.put(field + ".stockQuantity", "Initial stock must not be negative");
            }
            if (variant.id() != null && !existingVariantIds.contains(variant.id())) {
                errors.put(field + ".id", "Variant does not belong to this product");
            }
            if (size != null && color != null) {
                String combination = size.toLowerCase(Locale.ROOT) + "|" + color.toLowerCase(Locale.ROOT);
                if (!seenCombinations.add(combination)) {
                    errors.put(field, "Duplicate size and color combination");
                }
            }
            normalizedVariants.add(new VariantRequest(variant.id(), size, color, stock));
        }

        if (!errors.isEmpty()) {
            throw new InvalidCatalogRequestException("Product data is invalid", errors);
        }

        boolean duplicate = currentProductId == null
            ? productRepo.existsBySlugIgnoreCase(slug)
            : productRepo.existsBySlugIgnoreCaseAndIdNot(slug, currentProductId);
        if (duplicate) {
            throw new InvalidCatalogRequestException(
                "Product data is invalid",
                Map.of("slug", "A product with this slug already exists"));
        }

        return new Draft(
            name,
            slug,
            description,
            brand,
            material,
            basePrice.setScale(2, RoundingMode.HALF_UP),
            weightGrams,
            category,
            request == null || request.active() == null ? Boolean.TRUE : request.active(),
            normalizedVariants,
            tags
        );
    }

    // --- persistence -------------------------------------------------------

    private void applyDraft(Product product, Draft draft) {
        product.setName(draft.name());
        product.setSlug(draft.slug());
        product.setDescription(draft.description());
        product.setBrand(draft.brand());
        product.setMaterial(draft.material());
        product.setBasePrice(draft.basePrice());
        product.setWeightGrams(draft.weightGrams());
        product.setCategory(draft.category());
        product.setActive(draft.active());
        product.getTags().clear();
        product.getTags().addAll(draft.tags());
    }

    private void createVariants(Product product, List<VariantRequest> variants) {
        for (VariantRequest variant : variants) {
            createVariant(product, variant);
        }
    }

    private void createVariant(Product product, VariantRequest request) {
        ProductVariant variant = new ProductVariant();
        variant.setProduct(product);
        variant.setSize(request.size());
        variant.setColor(request.color());
        variant.setStockQuantity(0);
        ProductVariant saved = variantRepo.saveAndFlush(variant);
        inventoryService.initStock(
            saved.getId(), request.stockQuantity() == null ? 0 : request.stockQuantity());
    }

    private Product activeProduct(Long id) {
        if (id == null) {
            throw new ResourceNotFoundException("Product not found");
        }
        return productRepo.findById(id)
            .orElseThrow(() -> new ResourceNotFoundException("Product not found"));
    }

    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private String stripHtml(String value) {
        String trimmed = trimToNull(value);
        if (trimmed == null) {
            return null;
        }
        return HTML_TAG_PATTERN.matcher(trimmed).replaceAll("").trim();
    }

    private record Draft(
        String name,
        String slug,
        String description,
        String brand,
        String material,
        BigDecimal basePrice,
        int weightGrams,
        Category category,
        Boolean active,
        List<VariantRequest> variants,
        List<Tag> tags
    ) {
    }

    // ---- DTO mapping (batches variant and image lookups) ----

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
