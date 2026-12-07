package com.example.webApplication.Utility;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import com.example.webApplication.Exception.InvalidPageRequestException;

/**
 * Whitelisted sort fields for the admin user endpoints.
 *
 * JPQL/Criteria queries use the entity property names, while the native
 * deleted-user query needs the matching snake_case column names.
 */
public final class AdminUserSorting {
    private static final Map<String, String> COLUMNS_BY_PROPERTY = Map.ofEntries(
        Map.entry("id", "id"),
        Map.entry("email", "email"),
        Map.entry("phone", "phone"),
        Map.entry("fullName", "full_name"),
        Map.entry("role", "role"),
        Map.entry("accountStatus", "account_status"),
        Map.entry("emailVerified", "email_verified"),
        Map.entry("createdAt", "created_at"),
        Map.entry("updatedAt", "updated_at")
    );

    private AdminUserSorting() {
    }

    public static Pageable validate(Pageable pageable) {
        for (Sort.Order order : pageable.getSort()) {
            requireKnownProperty(order.getProperty());
        }
        return pageable;
    }

    public static Sort toColumnSort(Sort sort) {
        List<Sort.Order> orders = new ArrayList<>();
        for (Sort.Order order : sort) {
            orders.add(new Sort.Order(
                order.getDirection(),
                requireKnownProperty(order.getProperty())
            ));
        }
        return Sort.by(orders);
    }

    private static String requireKnownProperty(String property) {
        String column = COLUMNS_BY_PROPERTY.get(property);
        if (column == null) {
            throw new InvalidPageRequestException("invalid sort field: " + property);
        }
        return column;
    }
}
