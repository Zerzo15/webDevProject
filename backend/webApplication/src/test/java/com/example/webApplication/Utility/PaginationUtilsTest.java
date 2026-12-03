package com.example.webApplication.Utility;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import com.example.webApplication.Exception.InvalidPageRequestException;

class PaginationUtilsTest {
    @Test
    void createsPageableWithMultipleSortParameters() {
        Pageable pageable = PaginationUtils.createPageable(
            2,
            20,
            List.of("name,asc", "createdAt,desc")
        );

        assertThat(pageable.getPageNumber()).isEqualTo(2);
        assertThat(pageable.getPageSize()).isEqualTo(20);
        assertThat(pageable.getSort().getOrderFor("name").getDirection())
            .isEqualTo(Sort.Direction.ASC);
        assertThat(pageable.getSort().getOrderFor("createdAt").getDirection())
            .isEqualTo(Sort.Direction.DESC);
    }

    @Test
    void defaultsPageAndSizeWhenOmitted() {
        Pageable pageable = PaginationUtils.createPageable(null, null, null);

        assertThat(pageable.getPageNumber()).isEqualTo(0);
        assertThat(pageable.getPageSize()).isEqualTo(10);
        assertThat(pageable.getSort().isUnsorted()).isTrue();
    }

    @Test
    void acceptsOnlyAllowedPageSizes() {
        for (int size : List.of(10, 20, 50, 100)) {
            assertThat(PaginationUtils.validatePageSize(size)).isEqualTo(size);
        }
    }

    @Test
    void rejectsUnsupportedPageSize() {
        assertThatThrownBy(() -> PaginationUtils.validatePageSize(25))
            .isInstanceOf(InvalidPageRequestException.class)
            .hasMessageContaining("10, 20, 50, 100");
    }

    @Test
    void rejectsNegativePage() {
        assertThatThrownBy(() -> PaginationUtils.createPageable(-1, 10, null))
            .isInstanceOf(InvalidPageRequestException.class);
    }

    @Test
    void rejectsMalformedSort() {
        assertThatThrownBy(() -> PaginationUtils.parseSort(List.of("name")))
            .isInstanceOf(InvalidPageRequestException.class);
    }

    @Test
    void rejectsInvalidSortDirection() {
        assertThatThrownBy(() -> PaginationUtils.parseSort(List.of("name,sideways")))
            .isInstanceOf(InvalidPageRequestException.class);
    }
}
