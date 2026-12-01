# Shared pagination and filtering

## Page response

Use `PageResponse<T>` at the API boundary instead of returning Spring Data's `Page<T>` directly:

```java
Page<Category> result = categoryRepo.findAll(specification, pageable);
PageResponse<CategoryDto> response = PageResponse.from(
    result.map(categoryMapper::toDto)
);
```

The response contains:

- `content`: the current page items.
- `page`: zero-based page number.
- `size`: requested page size.
- `totalElements`: total matching records.
- `from`: one-based index of the first displayed record; `0` for an empty result.
- `to`: one-based index of the last displayed record; `0` for an empty result.

## Pagination and multiple sorting

Controllers should collect repeated query parameters as a list and delegate parsing to `PaginationUtils`:

```java
@GetMapping
public PageResponse<CategoryDto> list(
        @RequestParam(required = false) Integer page,
        @RequestParam(required = false) Integer size,
        @RequestParam(required = false) List<String> sort) {
    Pageable pageable = PaginationUtils.createPageable(page, size, sort);
    Page<Category> result = categoryRepo.findAll(pageable);
    return PageResponse.from(result.map(categoryMapper::toDto));
}
```

Supported request:

```text
GET /api/categories?page=0&size=20&sort=name,asc&sort=createdAt,desc
```

Allowed page sizes are only:

```text
10, 20, 50, 100
```

An omitted size defaults to `10`. Unsupported sizes and malformed sort expressions produce a controlled `400 Bad Request` through `InvalidPageRequestException`.

## Reusable filtering

Build entity-specific filters with `SpecificationBuilder<T>`:

```java
Specification<Category> specification = new SpecificationBuilder<Category>()
    .containsIgnoreCase("name", keyword)
    .equal("isActive", active)
    .equal("parent", parent)
    .greaterThanOrEqualTo("createdAt", createdFrom)
    .lessThanOrEqualTo("createdAt", createdTo)
    .build();

Page<Category> result = categoryRepo.findAll(specification, pageable);
```

A repository using specifications must extend `JpaSpecificationExecutor<T>` in addition to `JpaRepository<T, Long>`:

```java
public interface CategoryRepo
        extends JpaRepository<Category, Long>, JpaSpecificationExecutor<Category> {
}
```

Do not pass arbitrary client field names directly into `SpecificationBuilder`. Each feature controller or service must whitelist the fields that it allows for filtering and sorting.

## Ownership boundary

This shared infrastructure does not implement Category, Product, User, Voucher, Order, Cart, or Inventory endpoints. Feature owners should adopt it in their own modules.

## Verification

Run from `backend/webApplication`:

```bash
./mvnw -q -DskipTests compile
./mvnw -q -Dtest=PaginationUtilsTest,SpecificationBuilderTest test
./mvnw test
```
