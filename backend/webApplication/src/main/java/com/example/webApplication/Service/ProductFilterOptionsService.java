package com.example.webApplication.Service;

import java.math.BigDecimal;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.webApplication.Dto.FilterOptionsResponse;
import com.example.webApplication.Repository.ProductRepo;
import com.example.webApplication.Repository.ProductVariantRepo;

/** Doc size, mau va khoang gia thuc te tu database de frontend dung nut loc. */
@Service
public class ProductFilterOptionsService {

    /** Thu tu size chu quen thuoc; size khac xep sau. */
    private static final List<String> LETTER_SIZES =
        List.of("xxs", "xs", "s", "m", "l", "xl", "xxl", "xxxl", "free");

    /** Chu truoc, so sau (tang dan), cuoi cung la cac gia tri con lai theo bang chu cai. */
    static final Comparator<String> SIZE_ORDER = Comparator
        .comparingInt(ProductFilterOptionsService::sizeGroup)
        .thenComparingInt(ProductFilterOptionsService::sizeRank)
        .thenComparing(size -> size.toLowerCase(Locale.ROOT));

    private final ProductRepo productRepo;
    private final ProductVariantRepo variantRepo;

    public ProductFilterOptionsService(ProductRepo productRepo, ProductVariantRepo variantRepo) {
        this.productRepo = productRepo;
        this.variantRepo = variantRepo;
    }

    @Transactional(readOnly = true)
    public FilterOptionsResponse get() {
        List<String> sizes = variantRepo.findDistinctSizesOfActiveProducts().stream()
            .map(String::trim)
            .distinct()
            .sorted(SIZE_ORDER)
            .toList();
        List<String> colors = variantRepo.findDistinctColorsOfActiveProducts().stream()
            .map(String::trim)
            .distinct()
            .toList();

        BigDecimal min = null;
        BigDecimal max = null;
        List<Object[]> range = productRepo.findActivePriceRange();
        if (!range.isEmpty() && range.get(0) != null) {
            min = (BigDecimal) range.get(0)[0];
            max = (BigDecimal) range.get(0)[1];
        }
        return new FilterOptionsResponse(sizes, colors, min, max);
    }

    /** 0 = size chu, 1 = size so, 2 = khac. */
    private static int sizeGroup(String size) {
        String value = size.toLowerCase(Locale.ROOT);
        if (LETTER_SIZES.contains(value)) {
            return 0;
        }
        return isNumber(value) ? 1 : 2;
    }

    private static int sizeRank(String size) {
        String value = size.toLowerCase(Locale.ROOT);
        int letter = LETTER_SIZES.indexOf(value);
        if (letter >= 0) {
            return letter;
        }
        return isNumber(value) ? Integer.parseInt(value) : 0;
    }

    private static boolean isNumber(String value) {
        return value.matches("\\d{1,4}");
    }
}
