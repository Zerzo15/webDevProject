package com.example.webApplication.Service;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;

class ProductFilterOptionsServiceTest {

    @Test
    void sortsLetterSizesThenNumbersThenOthers() {
        List<String> sorted = List.of("40", "XL", "Free", "M", "9", "Khac", "S", "30", "XXL", "L")
            .stream().sorted(ProductFilterOptionsService.SIZE_ORDER).toList();

        assertThat(sorted).containsExactly("S", "M", "L", "XL", "XXL", "Free", "9", "30", "40", "Khac");
    }
}
