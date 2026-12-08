package com.example.webApplication.Service;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Comparator;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.webApplication.Dto.CategoryFilter;
import com.example.webApplication.Dto.CategoryRequest;
import com.example.webApplication.Dto.CategoryResponse;
import com.example.webApplication.Dto.PageResponse;
import com.example.webApplication.Entity.Category;
import com.example.webApplication.Entity.Product;
import com.example.webApplication.Exception.CatalogConflictException;
import com.example.webApplication.Exception.InvalidCatalogRequestException;
import com.example.webApplication.Exception.InvalidPageRequestException;
import com.example.webApplication.Exception.ResourceNotFoundException;
import com.example.webApplication.Repository.CategoryRepo;
import com.example.webApplication.Repository.ProductRepo;

import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;

/** Category CRUD: soft delete, trash, restore and guarded permanent delete. */
@Service
public class CategoryService {

    private static final Set<String> SORTABLE_FIELDS = Set.of(
        "id", "name", "slug", "displayOrder", "active", "createdAt", "updatedAt", "deletedAt"
    );

    /** Public sort names that differ from the JPA attribute names. */
    private static final Map<String, String> SORT_PROPERTY_ALIASES =
        Map.of("active", "isActive");
    private static final Pattern SLUG_PATTERN = Pattern.compile("^[a-z0-9]+(?:-[a-z0-9]+)*$");
    private static final Pattern HTML_TAG_PATTERN = Pattern.compile("<!--.*?-->|</?[A-Za-z][^>]*>", Pattern.DOTALL);
    private static final int MAX_NAME_LENGTH = 100;
    private static final int MAX_SLUG_LENGTH = 120;
    private static final int MAX_DESCRIPTION_LENGTH = 2000;
    private static final int MAX_PARENT_DEPTH = 32;

    private final CategoryRepo categoryRepo;
    private final ProductRepo productRepo;

    public CategoryService(CategoryRepo categoryRepo, ProductRepo productRepo) {
        this.categoryRepo = categoryRepo;
        this.productRepo = productRepo;
    }

    @Transactional(readOnly = true)
    public PageResponse<CategoryResponse> list(CategoryFilter filter, Pageable rawPageable) {
        assertSortable(rawPageable.getSort());
        Pageable pageable = translateSort(rawPageable);
        CategoryFilter safeFilter = filter == null
            ? new CategoryFilter(null, null, null, null, null, null, false)
            : filter;

        if (safeFilter.deletedOnly()) {
            return listDeleted(safeFilter, pageable);
        }

        Page<Category> page = categoryRepo.findAll(buildSpecification(safeFilter), pageable);
        return PageResponse.from(page.map(this::toResponse));
    }

    @Transactional(readOnly = true)
    public CategoryResponse get(Long id) {
        return toResponse(activeCategory(id));
    }

    @Transactional
    public CategoryResponse create(CategoryRequest request, String actor) {
        Category category = new Category();
        applyRequest(category, request, null);
        category.setCreatedBy(actor);
        try {
            return toResponse(categoryRepo.saveAndFlush(category));
        } catch (DataIntegrityViolationException ex) {
            throw new CatalogConflictException("A category with this slug already exists");
        }
    }

    @Transactional
    public CategoryResponse update(Long id, CategoryRequest request) {
        Category category = activeCategory(id);
        applyRequest(category, request, id);
        try {
            return toResponse(categoryRepo.saveAndFlush(category));
        } catch (DataIntegrityViolationException ex) {
            throw new CatalogConflictException("A category with this slug already exists");
        }
    }

    @Transactional
    public void softDelete(Long id, String actor) {
        Category category = activeCategory(id);
        if (productRepo.countByCategory_IdAndIsActiveTrue(category.getId()) > 0) {
            throw new CatalogConflictException(
                "Cannot delete a category that still has active products");
        }
        if (categoryRepo.countByParent_Id(category.getId()) > 0) {
            throw new CatalogConflictException(
                "Cannot delete a category that still has subcategories");
        }
        category.softDelete(actor == null || actor.isBlank() ? "system" : actor);
        categoryRepo.save(category);
    }

    @Transactional
    public void restore(Long id) {
        if (categoryRepo.findDeletedById(id).isEmpty()) {
            throw new ResourceNotFoundException("Deleted category not found");
        }
        if (categoryRepo.restoreDeletedById(id) != 1) {
            throw new CatalogConflictException("Category could not be restored");
        }
    }

    @Transactional
    public void purge(Long id) {
        if (categoryRepo.findDeletedById(id).isEmpty()) {
            throw new ResourceNotFoundException("Deleted category not found");
        }
        if (categoryRepo.countAllByParentIdIncludingDeleted(id) > 0) {
            throw new CatalogConflictException(
                "Cannot permanently delete a category that still has subcategories");
        }
        if (productRepo.countAllByCategoryIdIncludingDeleted(id) > 0) {
            throw new CatalogConflictException(
                "Cannot permanently delete a category that products still reference; "
                    + "move those products to another category first");
        }
        try {
            if (categoryRepo.hardDeleteById(id) != 1) {
                throw new ResourceNotFoundException("Deleted category not found");
            }
        } catch (DataIntegrityViolationException ex) {
            throw new CatalogConflictException(
                "Cannot permanently delete a category that products still reference; "
                    + "move those products to another category first");
        }
    }

    // --- validation -------------------------------------------------------

    private void applyRequest(Category category, CategoryRequest request, Long currentId) {
        Map<String, String> errors = new LinkedHashMap<>();

        String name = trimToNull(request == null ? null : request.name());
        if (name == null) {
            errors.put("name", "Category name is required");
        } else if (name.length() > MAX_NAME_LENGTH) {
            errors.put("name", "Category name must be at most " + MAX_NAME_LENGTH + " characters");
        }

        String rawSlug = trimToNull(request == null ? null : request.slug());
        String slug = rawSlug == null ? slugify(name) : rawSlug.toLowerCase(Locale.ROOT);
        if (slug == null) {
            errors.put("slug", "A slug is required; enter one because it cannot be derived from the name");
        } else if (slug.length() > MAX_SLUG_LENGTH) {
            errors.put("slug", "Slug must be at most " + MAX_SLUG_LENGTH + " characters");
        } else if (!SLUG_PATTERN.matcher(slug).matches()) {
            errors.put("slug", "Slug may only contain lowercase letters, digits and single hyphens");
        }

        String description = stripHtml(request == null ? null : request.description());
        if (description != null && description.length() > MAX_DESCRIPTION_LENGTH) {
            errors.put("description", "Description must be at most " + MAX_DESCRIPTION_LENGTH + " characters");
        }

        int displayOrder = request == null || request.displayOrder() == null
            ? 0
            : request.displayOrder();
        if (displayOrder < 0) {
            errors.put("displayOrder", "Display order must be zero or greater");
        }

        Category parent = null;
        Long parentId = request == null ? null : request.parentId();
        if (parentId != null) {
            if (parentId <= 0) {
                errors.put("parentId", "Parent category is invalid");
            } else {
                parent = categoryRepo.findById(parentId).orElse(null);
                if (parent == null) {
                    errors.put("parentId", "Parent category does not exist");
                } else if (currentId != null && createsCycle(currentId, parent)) {
                    errors.put("parentId", "A category cannot be its own ancestor");
                }
            }
        }

        if (errors.isEmpty()) {
            if (currentId == null && categoryRepo.existsBySlugIgnoreCase(slug)) {
                errors.put("slug", "A category with this slug already exists");
            }
            if (currentId != null && categoryRepo.existsBySlugIgnoreCaseAndIdNot(slug, currentId)) {
                errors.put("slug", "A category with this slug already exists");
            }
        }

        if (!errors.isEmpty()) {
            throw new InvalidCatalogRequestException("Category data is invalid", errors);
        }

        category.setName(name);
        category.setSlug(slug);
        category.setDescription(description);
        category.setParent(parent);
        category.setDisplayOrder(displayOrder);
        if (request == null || request.active() == null) {
            category.setActive(currentId == null || category.isActive());
        } else {
            category.setActive(request.active());
        }
    }

    private boolean createsCycle(Long currentId, Category proposedParent) {
        Category cursor = proposedParent;
        int depth = 0;
        while (cursor != null && depth++ < MAX_PARENT_DEPTH) {
            if (cursor.getId() == currentId) {
                return true;
            }
            cursor = cursor.getParent();
        }
        return depth >= MAX_PARENT_DEPTH;
    }

    // --- queries ----------------------------------------------------------

    private Specification<Category> buildSpecification(CategoryFilter filter) {
        Specification<Category> spec = (root, query, cb) -> cb.conjunction();

        String keyword = filter.normalizedKeyword();
        if (keyword != null) {
            String like = "%" + keyword + "%";
            spec = spec.and((root, query, cb) -> cb.or(
                cb.like(cb.lower(root.<String>get("name")), like),
                cb.like(cb.lower(root.<String>get("slug")), like),
                cb.like(cb.lower(root.<String>get("description")), like)
            ));
        }
        if (filter.parentId() != null) {
            spec = spec.and((root, query, cb) ->
                cb.equal(root.get("parent").get("id"), filter.parentId()));
        }
        if (filter.active() != null) {
            spec = spec.and((root, query, cb) ->
                cb.equal(root.get("isActive"), filter.active()));
        }
        if (filter.hasProducts() != null) {
            spec = spec.and(hasProductsSpecification(filter.hasProducts()));
        }
        if (filter.createdFrom() != null) {
            spec = spec.and((root, query, cb) ->
                cb.greaterThanOrEqualTo(root.<java.time.Instant>get("createdAt"), filter.createdFrom()));
        }
        if (filter.createdTo() != null) {
            spec = spec.and((root, query, cb) ->
                cb.lessThanOrEqualTo(root.<java.time.Instant>get("createdAt"), filter.createdTo()));
        }
        return spec;
    }

    private Specification<Category> hasProductsSpecification(boolean hasProducts) {
        return (root, query, cb) -> {
            Subquery<Long> subquery = query.subquery(Long.class);
            Root<Product> product = subquery.from(Product.class);
            subquery.select(product.get("id"))
                .where(cb.equal(product.get("category"), root));
            return hasProducts ? cb.exists(subquery) : cb.not(cb.exists(subquery));
        };
    }

    private PageResponse<CategoryResponse> listDeleted(CategoryFilter filter, Pageable pageable) {
        List<Category> all = new ArrayList<>(categoryRepo.findDeletedCategories(filter.normalizedKeyword()));
        Comparator<Category> order = deletedOrder(pageable.getSort());
        if (order != null) {
            all.sort(order);
        }
        long total = all.size();
        long offset = pageable.getOffset();
        int start = offset >= total ? (int) total : (int) offset;
        int end = Math.min(start + pageable.getPageSize(), (int) total);
        List<CategoryResponse> content = all.subList(start, end).stream()
            .map(this::toResponse)
            .toList();
        return PageResponse.from(new PageImpl<>(content, pageable, total));
    }

    /** Builds the in-memory order for the trash list; null keeps the query's deleted_at DESC. */
    private static Comparator<Category> deletedOrder(Sort sort) {
        if (sort == null || sort.isUnsorted()) {
            return null;
        }
        Comparator<Category> result = null;
        for (Sort.Order order : sort) {
            Comparator<Category> next = switch (order.getProperty()) {
                case "id" -> Comparator.comparingLong(Category::getId);
                case "name" -> Comparator.comparing(Category::getName, Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER));
                case "slug" -> Comparator.comparing(Category::getSlug, Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER));
                case "displayOrder" -> Comparator.comparingInt(Category::getDisplayOrder);
                case "isActive" -> Comparator.comparing(Category::isActive);
                case "createdAt" -> Comparator.comparing(Category::getCreatedAt, Comparator.nullsLast(Comparator.naturalOrder()));
                case "updatedAt" -> Comparator.comparing(Category::getUpdatedAt, Comparator.nullsLast(Comparator.naturalOrder()));
                case "deletedAt" -> Comparator.comparing(Category::getDeletedAt, Comparator.nullsLast(Comparator.naturalOrder()));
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

    private Category activeCategory(Long id) {
        if (id == null) {
            throw new ResourceNotFoundException("Category not found");
        }
        return categoryRepo.findById(id)
            .orElseThrow(() -> new ResourceNotFoundException("Category not found"));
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

    // --- helpers ----------------------------------------------------------

    private CategoryResponse toResponse(Category category) {
        Category parent = category.getParent();
        return new CategoryResponse(
            category.getId(),
            category.getName(),
            category.getSlug(),
            category.getDescription(),
            parent == null ? null : parent.getId(),
            parent == null ? null : parent.getName(),
            category.getDisplayOrder(),
            category.isActive(),
            category.getCreatedAt(),
            category.getCreatedBy(),
            category.getUpdatedAt(),
            category.getUpdatedBy(),
            category.getDeletedAt(),
            category.getDeletedBy()
        );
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

    static String slugify(String value) {
        if (value == null) {
            return null;
        }
        String normalized = Normalizer.normalize(value, Normalizer.Form.NFD)
            .replaceAll("\\p{InCombiningDiacriticalMarks}+", "")
            .replace('đ', 'd')
            .replace('Đ', 'D')
            .toLowerCase(Locale.ROOT);
        String slug = normalized
            .replaceAll("[^a-z0-9]+", "-")
            .replaceAll("^-+", "")
            .replaceAll("-+$", "");
        return slug.isEmpty() ? null : slug;
    }
}
