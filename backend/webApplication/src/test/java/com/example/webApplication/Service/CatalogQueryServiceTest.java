package com.example.webApplication.Service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import org.springframework.data.jpa.domain.Specification;

import com.example.webApplication.Dto.ProductFilter;
import com.example.webApplication.Entity.Product;
import com.example.webApplication.Entity.ProductVariant;
import com.example.webApplication.Repository.ProductRepo;

import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.Path;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;

/**
 * Verifies WELO-10: variant filters (size, color, inStock) must be evaluated
 * on a single ProductVariant subquery rather than independent EXISTS subqueries.
 */
class CatalogQueryServiceTest {

    private final CatalogQueryService service =
        new CatalogQueryService(mock(ProductRepo.class), mock(ProductService.class));

    @Test
    @SuppressWarnings("unchecked")
    void sizeColorAndInStockCombineIntoSingleVariantSubquery() {
        ProductFilter filter = new ProductFilter(
            null, null, null, null, null, true, true, "M", "Đen", null, null, false);

        CriteriaQuery<Product> query = mock(CriteriaQuery.class);
        Subquery<Long> subquery = mock(Subquery.class);
        Root<Product> root = mock(Root.class);
        Root<ProductVariant> variant = mock(Root.class);
        CriteriaBuilder cb = mockCriteriaBuilder(query, subquery, root, variant);

        Specification<Product> spec = service.buildSpecification(filter);
        spec.toPredicate(root, query, cb);

        verify(query, times(1)).subquery(Long.class);
        verify(cb, times(1)).exists(subquery);
        verify(cb, times(1)).equal(any(), eq("m"));
        verify(cb, times(1)).equal(any(), eq("đen"));
        verify(cb, times(1)).greaterThan(any(), eq(0));
    }

    @Test
    @SuppressWarnings("unchecked")
    void outOfStockWithSizeAndColorNegatesSingleVariantSubquery() {
        ProductFilter filter = new ProductFilter(
            null, null, null, null, null, false, true, "XL", "Xám", null, null, false);

        CriteriaQuery<Product> query = mock(CriteriaQuery.class);
        Subquery<Long> subquery = mock(Subquery.class);
        Root<Product> root = mock(Root.class);
        Root<ProductVariant> variant = mock(Root.class);
        CriteriaBuilder cb = mockCriteriaBuilder(query, subquery, root, variant);

        Specification<Product> spec = service.buildSpecification(filter);
        spec.toPredicate(root, query, cb);

        // Two subqueries: EXISTS(size, color) AND NOT EXISTS(size, color, stock > 0)
        verify(query, times(2)).subquery(Long.class);
        verify(cb, times(1)).exists(subquery);
        verify(cb, times(1)).not(any());
        verify(cb, times(2)).equal(any(), eq("xl"));
        verify(cb, times(2)).equal(any(), eq("xám"));
        verify(cb, times(1)).greaterThan(any(), eq(0));
    }

    @Test
    @SuppressWarnings("unchecked")
    void singleVariantAttributeUsesSingleSubqueryWithoutStockPredicate() {
        ProductFilter filter = new ProductFilter(
            null, null, null, null, null, null, true, "L", null, null, null, false);

        CriteriaQuery<Product> query = mock(CriteriaQuery.class);
        Subquery<Long> subquery = mock(Subquery.class);
        Root<Product> root = mock(Root.class);
        Root<ProductVariant> variant = mock(Root.class);
        CriteriaBuilder cb = mockCriteriaBuilder(query, subquery, root, variant);

        Specification<Product> spec = service.buildSpecification(filter);
        Predicate result = spec.toPredicate(root, query, cb);

        assertThat(result).isNotNull();
        verify(query, times(1)).subquery(Long.class);
        verify(cb, times(1)).equal(any(), eq("l"));
        verify(cb, times(0)).greaterThan(any(), anyInt());
    }

    @Test
    @SuppressWarnings("unchecked")
    void keywordSearchNormalizesHyphensAcrossAllFourColumns() {
        ProductFilter hyphenFilter = new ProductFilter(
            "Dry-Fit", null, null, null, null, null, true, null, null, null, null, false);
        ProductFilter spaceFilter = new ProductFilter(
            "  dry fit  ", null, null, null, null, null, true, null, null, null, null, false);

        assertThat(spaceFilter.keywordTokens()).containsExactly("dry", "fit");
        assertThat(hyphenFilter.keywordTokens()).containsExactly("dry", "fit");

        CriteriaQuery<Product> query = mock(CriteriaQuery.class);
        Subquery<Long> subquery = mock(Subquery.class);
        Root<Product> root = mock(Root.class);
        Root<ProductVariant> variant = mock(Root.class);
        CriteriaBuilder cb = mockCriteriaBuilder(query, subquery, root, variant);

        service.buildSpecification(hyphenFilter).toPredicate(root, query, cb);

        // 2 tokens ("dry", "fit") x 4 columns (name, slug, brand, material) = 8 LIKEs with ESCAPE '\\'
        verify(cb, times(4)).like(any(Expression.class), eq("%dry%"), eq('\\'));
        verify(cb, times(4)).like(any(Expression.class), eq("%fit%"), eq('\\'));
        // Each column wraps lower(col) in 2 replace() calls (for '-' and '_'): 2 tokens x 4 cols x 2 = 16
        verify(cb, times(16)).function(eq("replace"), eq(String.class), any(), any(), any());
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static CriteriaBuilder mockCriteriaBuilder(
            CriteriaQuery<Product> query,
            Subquery<Long> subquery,
            Root<Product> root,
            Root<ProductVariant> variant) {
        CriteriaBuilder cb = mock(CriteriaBuilder.class);
        Predicate dummyPredicate = mock(Predicate.class);
        Path anyPath = mock(Path.class);
        Expression lowerExpr = mock(Expression.class);

        when(query.subquery(Long.class)).thenReturn(subquery);
        when(subquery.from(ProductVariant.class)).thenReturn(variant);
        when(subquery.select(any())).thenReturn(subquery);
        when(subquery.where(any(Predicate[].class))).thenReturn(subquery);

        when(root.get(anyString())).thenReturn(anyPath);
        when(variant.get(anyString())).thenReturn(anyPath);
        when(anyPath.get(anyString())).thenReturn(anyPath);

        when(cb.conjunction()).thenReturn(dummyPredicate);
        when(cb.and(any(), any())).thenReturn(dummyPredicate);
        when(cb.or(any(), any(), any(), any())).thenReturn(dummyPredicate);
        when(cb.equal(any(), any())).thenReturn(dummyPredicate);
        when(cb.lower(any())).thenReturn(lowerExpr);
        when(cb.literal(anyString())).thenReturn(lowerExpr);
        when(cb.function(anyString(), eq(String.class), any(), any(), any())).thenReturn(lowerExpr);
        when(cb.like(any(Expression.class), anyString(), eq('\\'))).thenReturn(dummyPredicate);
        when(cb.greaterThan(any(), anyInt())).thenReturn(dummyPredicate);
        when(cb.exists(any())).thenReturn(dummyPredicate);
        when(cb.not(any())).thenReturn(dummyPredicate);
        return cb;
    }
}
