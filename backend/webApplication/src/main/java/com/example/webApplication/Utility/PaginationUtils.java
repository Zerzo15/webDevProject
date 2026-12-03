package com.example.webApplication.Utility;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import com.example.webApplication.Exception.InvalidPageRequestException;

/**
 * Shared parsing and validation for page and sort query parameters.
 *
 * Supported examples:
 *   page=0&size=20
 *   sort=name,asc&sort=createdAt,desc
 */
public final class PaginationUtils {
    public static final int DEFAULT_PAGE = 0;
    public static final int DEFAULT_SIZE = 10;
    public static final Set<Integer> ALLOWED_PAGE_SIZES = Set.of(10, 20, 50, 100);

    private static final Pattern PROPERTY_PATTERN =
        Pattern.compile("[A-Za-z][A-Za-z0-9_.]*");

    private PaginationUtils() {
    }

    public static Pageable createPageable(Integer page, Integer size, List<String> sortParameters) {
        int validatedPage = page == null ? DEFAULT_PAGE : page;
        if (validatedPage < 0) {
            throw new InvalidPageRequestException("page must be zero or greater");
        }

        int validatedSize = validatePageSize(size);
        Sort sort = parseSort(sortParameters);
        return PageRequest.of(validatedPage, validatedSize, sort);
    }

    public static int validatePageSize(Integer size) {
        int requestedSize = size == null ? DEFAULT_SIZE : size;
        if (!ALLOWED_PAGE_SIZES.contains(requestedSize)) {
            throw new InvalidPageRequestException(
                "size must be one of: 10, 20, 50, 100"
            );
        }
        return requestedSize;
    }

    public static Sort parseSort(List<String> sortParameters) {
        if (sortParameters == null || sortParameters.isEmpty()) {
            return Sort.unsorted();
        }

        List<Sort.Order> orders = new ArrayList<>();
        for (String sortParameter : sortParameters) {
            if (sortParameter == null || sortParameter.isBlank()) {
                throw new InvalidPageRequestException(
                    "sort must use the format field,asc or field,desc"
                );
            }

            String[] parts = sortParameter.split(",", -1);
            if (parts.length != 2) {
                throw new InvalidPageRequestException(
                    "sort must use the format field,asc or field,desc"
                );
            }

            String property = parts[0].trim();
            String direction = parts[1].trim();
            if (!PROPERTY_PATTERN.matcher(property).matches()) {
                throw new InvalidPageRequestException("invalid sort field: " + property);
            }

            Sort.Direction parsedDirection;
            try {
                parsedDirection = Sort.Direction.fromString(direction);
            } catch (IllegalArgumentException ex) {
                throw new InvalidPageRequestException(
                    "sort direction must be asc or desc"
                );
            }

            orders.add(new Sort.Order(parsedDirection, property));
        }

        return Sort.by(orders);
    }
}
