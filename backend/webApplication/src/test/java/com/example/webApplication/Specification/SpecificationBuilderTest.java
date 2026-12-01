package com.example.webApplication.Specification;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.data.jpa.domain.Specification;
import com.example.webApplication.Entity.Category;

class SpecificationBuilderTest {
    @Test
    void ignoresNullAndBlankOptionalFilters() {
        Specification<Category> specification = new SpecificationBuilder<Category>()
            .equal("name", null)
            .containsIgnoreCase("name", " ")
            .greaterThanOrEqualTo("createdAt", (Instant) null)
            .build();

        assertThat(specification).isNull();
    }

    @Test
    void buildsCombinedFilters() {
        Specification<Category> specification = new SpecificationBuilder<Category>()
            .containsIgnoreCase("name", "shirt")
            .equal("isActive", true)
            .in("slug", List.of("shirts", "tops"))
            .isNotNull("createdAt")
            .build();

        assertThat(specification).isNotNull();
    }
}
