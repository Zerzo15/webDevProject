package com.example.webApplication.Service;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Comparator;
import java.util.Map;
import java.util.Set;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.webApplication.Dto.PageResponse;
import com.example.webApplication.Dto.ProductFilter;
import com.example.webApplication.Dto.ProductResponse;
import com.example.webApplication.Entity.Product;
import com.example.webApplication.Entity.ProductVariant;
import com.example.webApplication.Entity.Tag;
import com.example.webApplication.Exception.InvalidPageRequestException;
import com.example.webApplication.Repository.ProductRepo;

import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;

/** Read-side product queries: filters, sorting whitelist and pagination. */
@Service
public class CatalogQueryService {

    private static final Set<String> SORTABLE_FIELDS = Set.of(
        "id", "name", "slug", "basePrice", "weightGrams", "active",
        "createdAt", "updatedAt", "deletedAt"
    );

    /** Public sort names that differ from the JPA attribute names. */
    private static final Map<String, String> SORT_PROPERTY_ALIASES =
        Map.of("active", "isActive");

    private final ProductRepo productRepo;
    private final ProductService productService;

    public CatalogQueryService(ProductRepo productRepo, ProductService productService) {
        this.productRepo = productRepo;
        this.productService = productService;
    }

    @Transactional(readOnly = true)
    public PageResponse<ProductResponse> list(ProductFilter filter, Pageable rawPageable) {
        assertSortable(rawPageable.getSort());
        Pageable pageable = translateSort(rawPageable);
        ProductFilter safeFilter = filter == null
            ? new ProductFilter(null, null, null, null, null, null, null, null, null, null, null, false)
            : filter;

        if (safeFilter.deletedOnly()) {
            return listDeleted(safeFilter, pageable);
        }

        Page<Product> page = productRepo.findAll(buildSpecification(safeFilter), pageable);
        Page<ProductResponse> mapped = new PageImpl<>(
            productService.toResponses(page.getContent()),
            pageable,
            page.getTotalElements()
        );
        return PageResponse.from(mapped);
    }

    Specification<Product> buildSpecification(ProductFilter filter) {
        Specification<Product> spec = (root, query, cb) -> cb.conjunction();

        String[] tokens = filter.keywordTokens();
        for (String token : tokens) {
            String escaped = token.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
            String like = "%" + escaped + "%";
            spec = spec.and((root, query, cb) -> cb.or(
                cb.like(normalizedColumn(cb, root.<String>get("name")), like, '\\'),
                cb.like(normalizedColumn(cb, root.<String>get("slug")), like, '\\'),
                cb.like(normalizedColumn(cb, root.<String>get("brand")), like, '\\'),
                cb.like(normalizedColumn(cb, root.<String>get("material")), like, '\\')
            ));
        }
        if (filter.categoryId() != null) {
            spec = spec.and((root, query, cb) ->
                cb.equal(root.get("category").get("id"), filter.categoryId()));
        }
        if (filter.minPrice() != null) {
            spec = spec.and((root, query, cb) ->
                cb.greaterThanOrEqualTo(
                    root.<java.math.BigDecimal>get("basePrice"), filter.minPrice()));
        }
        if (filter.maxPrice() != null) {
            spec = spec.and((root, query, cb) ->
                cb.lessThanOrEqualTo(
                    root.<java.math.BigDecimal>get("basePrice"), filter.maxPrice()));
        }
        if (filter.active() != null) {
            spec = spec.and((root, query, cb) ->
                cb.equal(root.get("isActive"), filter.active()));
        }
        if (filter.tagId() != null) {
            spec = spec.and(tagSpecification(filter.tagId()));
        }
        String variantSize = filter.size() != null && !filter.size().isBlank() ? filter.size().trim() : null;
        String variantColor = filter.color() != null && !filter.color().isBlank() ? filter.color().trim() : null;
        if (variantSize != null || variantColor != null || Boolean.TRUE.equals(filter.inStock())) {
            spec = spec.and(matchingVariantSpecification(
                variantSize, variantColor, Boolean.TRUE.equals(filter.inStock())));
        }
        if (Boolean.FALSE.equals(filter.inStock())) {
            spec = spec.and(outOfStockSpecification(variantSize, variantColor));
        }
        if (filter.createdFrom() != null) {
            spec = spec.and((root, query, cb) -> cb.greaterThanOrEqualTo(
                root.<Instant>get("createdAt"), filter.createdFrom()));
        }
        if (filter.createdTo() != null) {
            spec = spec.and((root, query, cb) -> cb.lessThanOrEqualTo(
                root.<Instant>get("createdAt"), filter.createdTo()));
        }
        return spec;
    }

    private static Expression<String> normalizedColumn(
            CriteriaBuilder cb,
            Expression<String> column) {
        Expression<String> lowered = cb.lower(column);
        Expression<String> noHyphen =
            cb.function("replace", String.class, lowered, cb.literal("-"), cb.literal(" "));
        return cb.function("replace", String.class, noHyphen, cb.literal("_"), cb.literal(" "));
    }

    private Specification<Product> tagSpecification(long tagId) {
        return (root, query, cb) -> {
            Subquery<Long> subquery = query.subquery(Long.class);
            Root<Product> product = subquery.from(Product.class);
            Join<Product, Tag> tags = product.join("tags");
            subquery.select(product.get("id")).where(
                cb.equal(product.get("id"), root.get("id")),
                cb.equal(tags.get("id"), tagId));
            return cb.exists(subquery);
        };
    }

    private Specification<Product> matchingVariantSpecification(String size, String color, boolean requireInStock) {
        return (root, query, cb) -> {
            Subquery<Long> subquery = query.subquery(Long.class);
            Root<ProductVariant> variant = subquery.from(ProductVariant.class);
            List<jakarta.persistence.criteria.Predicate> predicates = new ArrayList<>();
            predicates.add(cb.equal(variant.get("product").get("id"), root.get("id")));
            if (size != null) {
                predicates.add(cb.equal(cb.lower(variant.<String>get("size")), size.toLowerCase()));
            }
            if (color != null) {
                predicates.add(cb.equal(cb.lower(variant.<String>get("color")), color.toLowerCase()));
            }
            if (requireInStock) {
                predicates.add(cb.greaterThan(variant.<Integer>get("stockQuantity"), 0));
            }
            subquery.select(variant.get("id")).where(predicates.toArray(new jakarta.persistence.criteria.Predicate[0]));
            return cb.exists(subquery);
        };
    }

    private Specification<Product> outOfStockSpecification(String size, String color) {
        return (root, query, cb) -> {
            Subquery<Long> subquery = query.subquery(Long.class);
            Root<ProductVariant> variant = subquery.from(ProductVariant.class);
            List<jakarta.persistence.criteria.Predicate> predicates = new ArrayList<>();
            predicates.add(cb.equal(variant.get("product").get("id"), root.get("id")));
            if (size != null) {
                predicates.add(cb.equal(cb.lower(variant.<String>get("size")), size.toLowerCase()));
            }
            if (color != null) {
                predicates.add(cb.equal(cb.lower(variant.<String>get("color")), color.toLowerCase()));
            }
            predicates.add(cb.greaterThan(variant.<Integer>get("stockQuantity"), 0));
            subquery.select(variant.get("id")).where(predicates.toArray(new jakarta.persistence.criteria.Predicate[0]));
            return cb.not(cb.exists(subquery));
        };
    }

    private PageResponse<ProductResponse> listDeleted(ProductFilter filter, Pageable pageable) {
        List<Product> all = new ArrayList<>(productRepo.findDeletedProducts(filter.normalizedKeyword()));
        Comparator<Product> order = deletedOrder(pageable.getSort());
        if (order != null) {
            all.sort(order);
        }
        long total = all.size();
        long offset = pageable.getOffset();
        int start = offset >= total ? (int) total : (int) offset;
        int end = Math.min(start + pageable.getPageSize(), (int) total);
        Page<ProductResponse> page = new PageImpl<>(
            productService.toResponses(all.subList(start, end)), pageable, total);
        return PageResponse.from(page);
    }

    private Pageable translateSort(Pageable pageable) {
        Sort sort = pageable.getSort();
        if (sort == null || sort.isUnsorted()) {
            return pageable;
        }
        List<Sort.Order> orders = new ArrayList<>();
        for (Sort.Order order : sort) {
            orders.add(new Sort.Order(
                order.getDirection(),
                SORT_PROPERTY_ALIASES.getOrDefault(order.getProperty(), order.getProperty())));
        }
        return PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), Sort.by(orders));
    }

    private void assertSortable(Sort sort) {
        if (sort == null || sort.isUnsorted()) {
            return;
        }
        for (Sort.Order order : sort) {
            if (!SORTABLE_FIELDS.contains(order.getProperty())) {
                throw new InvalidPageRequestException(
                    "Unsupported sort field: " + order.getProperty());
            }
        }
    }

    /** Builds the in-memory order for the trash list; null keeps the query's deleted_at DESC. */
    private static Comparator<Product> deletedOrder(Sort sort) {
        if (sort == null || sort.isUnsorted()) {
            return null;
        }
        Comparator<Product> result = null;
        for (Sort.Order order : sort) {
            Comparator<Product> next = switch (order.getProperty()) {
                case "id" -> Comparator.comparingLong(Product::getId);
                case "name" -> Comparator.comparing(Product::getName, Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER));
                case "slug" -> Comparator.comparing(Product::getSlug, Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER));
                case "basePrice" -> Comparator.comparing(Product::getBasePrice, Comparator.nullsLast(Comparator.naturalOrder()));
                case "weightGrams" -> Comparator.comparingInt(Product::getWeightGrams);
                case "isActive" -> Comparator.comparing(Product::isActive);
                case "createdAt" -> Comparator.comparing(Product::getCreatedAt, Comparator.nullsLast(Comparator.naturalOrder()));
                case "updatedAt" -> Comparator.comparing(Product::getUpdatedAt, Comparator.nullsLast(Comparator.naturalOrder()));
                case "deletedAt" -> Comparator.comparing(Product::getDeletedAt, Comparator.nullsLast(Comparator.naturalOrder()));
                default -> null;
            };
            if (next == null) {
                continue;
            }
            if (order.isDescending()) {
                next = next.reversed();
            }
            result = result == null ? next : result.thenComparing(next);
        }
        return result;
    }
}
