package com.example.webApplication.Specification;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.domain.Specification;

/**
 * Small reusable builder for common Spring Data JPA filters.
 *
 * The caller supplies field names that are valid for the target entity.
 * Do not pass raw client field names without a whitelist in a controller or
 * service. Use PaginationUtils for client sort validation.
 *
 * @param <T> entity type
 */
public final class SpecificationBuilder<T> {
    private final List<Specification<T>> specifications = new ArrayList<>();

    public SpecificationBuilder<T> equal(String field, Object value) {
        if (value != null) {
            specifications.add((root, query, criteriaBuilder) ->
                criteriaBuilder.equal(root.get(field), value));
        }
        return this;
    }

    public SpecificationBuilder<T> notEqual(String field, Object value) {
        if (value != null) {
            specifications.add((root, query, criteriaBuilder) ->
                criteriaBuilder.notEqual(root.get(field), value));
        }
        return this;
    }

    public SpecificationBuilder<T> containsIgnoreCase(String field, String value) {
        if (value != null && !value.isBlank()) {
            String pattern = "%" + value.trim().toLowerCase() + "%";
            specifications.add((root, query, criteriaBuilder) ->
                criteriaBuilder.like(
                    criteriaBuilder.lower(root.get(field).as(String.class)),
                    pattern
                ));
        }
        return this;
    }

    public <Y extends Comparable<? super Y>> SpecificationBuilder<T> greaterThanOrEqualTo(
            String field, Y value) {
        if (value != null) {
            specifications.add((root, query, criteriaBuilder) ->
                criteriaBuilder.greaterThanOrEqualTo(root.<Y>get(field), value));
        }
        return this;
    }

    public <Y extends Comparable<? super Y>> SpecificationBuilder<T> lessThanOrEqualTo(
            String field, Y value) {
        if (value != null) {
            specifications.add((root, query, criteriaBuilder) ->
                criteriaBuilder.lessThanOrEqualTo(root.<Y>get(field), value));
        }
        return this;
    }

    public SpecificationBuilder<T> in(String field, Collection<?> values) {
        if (values != null && !values.isEmpty()) {
            specifications.add((root, query, criteriaBuilder) ->
                root.get(field).in(values));
        }
        return this;
    }

    public SpecificationBuilder<T> isNull(String field) {
        specifications.add((root, query, criteriaBuilder) ->
            criteriaBuilder.isNull(root.get(field)));
        return this;
    }

    public SpecificationBuilder<T> isNotNull(String field) {
        specifications.add((root, query, criteriaBuilder) ->
            criteriaBuilder.isNotNull(root.get(field)));
        return this;
    }

    public Specification<T> build() {
        Specification<T> result = null;
        for (Specification<T> specification : specifications) {
            result = result == null ? specification : result.and(specification);
        }
        return result;
    }
}
