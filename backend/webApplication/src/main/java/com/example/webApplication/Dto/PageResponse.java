package com.example.webApplication.Dto;

import java.util.List;
import org.springframework.data.domain.Page;

/**
 * Stable API pagination metadata plus the current page content.
 *
 * @param <T> response item type
 */
public record PageResponse<T>(
    List<T> content,
    int page,
    int size,
    long totalElements,
    long from,
    long to
) {
    public PageResponse {
        content = List.copyOf(content == null ? List.of() : content);
        if (page < 0) {
            throw new IllegalArgumentException("page must not be negative");
        }
        if (size <= 0) {
            throw new IllegalArgumentException("size must be greater than zero");
        }
        if (totalElements < 0) {
            throw new IllegalArgumentException("totalElements must not be negative");
        }
        if (from < 0 || to < from) {
            throw new IllegalArgumentException("invalid pagination range");
        }
    }

    public static <T> PageResponse<T> from(Page<T> page) {
        if (page == null) {
            throw new IllegalArgumentException("page must not be null");
        }

        boolean empty = page.getTotalElements() == 0 || page.getNumberOfElements() == 0;
        long from = empty
            ? 0
            : (long) page.getNumber() * page.getSize() + 1;
        long to = empty
            ? 0
            : from + page.getNumberOfElements() - 1;

        return new PageResponse<>(
            page.getContent(),
            page.getNumber(),
            page.getSize(),
            page.getTotalElements(),
            from,
            to
        );
    }
}
