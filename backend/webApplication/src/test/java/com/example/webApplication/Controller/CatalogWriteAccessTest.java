package com.example.webApplication.Controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;

/**
 * Staff khong duoc tao/sua/xoa san pham, danh muc, tag. Luat URL trong SecurityConfiguration
 * da chan, nhung @PreAuthorize cung phai khop de hai lop khong lech nhau.
 */
class CatalogWriteAccessTest {

    private static final String ADMIN_ONLY = "hasRole('ADMIN')";

    @Test
    void everyWriteEndpointOfProductCategoryAndTagRequiresAdminOnly() {
        List<String> wrong = new ArrayList<>();
        int checked = 0;
        for (Class<?> controller : List.of(ProductController.class, CategoryController.class, TagController.class)) {
            for (Method method : controller.getDeclaredMethods()) {
                if (!isWrite(method)) {
                    continue;
                }
                checked++;
                PreAuthorize rule = method.getAnnotation(PreAuthorize.class);
                if (rule == null || !ADMIN_ONLY.equals(rule.value())) {
                    wrong.add(controller.getSimpleName() + "." + method.getName());
                }
            }
        }
        assertFalse(checked == 0, "no write endpoints found");
        assertEquals(List.of(), wrong, "write endpoints that Staff could reach");
    }

    private static boolean isWrite(Method method) {
        return method.isAnnotationPresent(PostMapping.class)
            || method.isAnnotationPresent(PutMapping.class)
            || method.isAnnotationPresent(PatchMapping.class)
            || method.isAnnotationPresent(DeleteMapping.class);
    }
}
