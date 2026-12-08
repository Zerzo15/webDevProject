package com.example.webApplication.Service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicLong;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;

import com.example.webApplication.Dto.ProductRequest;
import com.example.webApplication.Dto.VariantRequest;
import com.example.webApplication.Entity.Product;
import com.example.webApplication.Entity.ProductImage;
import com.example.webApplication.Entity.ProductVariant;
import com.example.webApplication.Exception.CatalogConflictException;
import com.example.webApplication.Exception.InvalidCatalogRequestException;
import com.example.webApplication.Exception.InvalidPageRequestException;
import com.example.webApplication.Repository.CategoryRepo;
import com.example.webApplication.Repository.ProductImageRepo;
import com.example.webApplication.Repository.ProductRepo;
import com.example.webApplication.Repository.ProductVariantRepo;
import com.example.webApplication.Repository.TagRepo;

@ExtendWith(MockitoExtension.class)
class ProductServiceTest {

    @Mock
    private ProductRepo productRepo;

    @Mock
    private ProductVariantRepo variantRepo;

    @Mock
    private CategoryRepo categoryRepo;

    @Mock
    private TagRepo tagRepo;

    @Mock
    private ImageStorageService imageStorageService;

    @Mock
    private InventoryService inventoryService;

    @Mock
    private ProductImageRepo imageRepo;

    private ProductService service;

    @BeforeEach
    void setUp() {
        service = new ProductService(
            productRepo, variantRepo, categoryRepo, tagRepo, imageRepo, imageStorageService,
            inventoryService);
    }

    @Test
    void createsNestedVariantsThroughInventoryService() {
        when(productRepo.saveAndFlush(any(Product.class))).thenAnswer(invocation -> {
            Product product = invocation.getArgument(0);
            product.setId(10L);
            return product;
        });
        AtomicLong variantIds = new AtomicLong(100L);
        when(variantRepo.saveAndFlush(any(ProductVariant.class))).thenAnswer(invocation -> {
            ProductVariant variant = invocation.getArgument(0);
            variant.setId(variantIds.getAndIncrement());
            return variant;
        });

        service.create(
            new ProductRequest(
                "Áo thun", "ao-thun", null, null, null, new BigDecimal("199000"), 200,
                null, true,
                List.of(
                    new VariantRequest(null, "M", "Đen", 5),
                    new VariantRequest(null, "L", "Đen", 7)),
                List.of()),
            "admin");

        verify(inventoryService).initStock(100L, 5);
        verify(inventoryService).initStock(101L, 7);
    }

    @Test
    void rejectsDuplicateSlugAsAFieldError() {
        when(productRepo.existsBySlugIgnoreCase("ao-thun")).thenReturn(true);

        Throwable thrown = catchThrowable(() -> service.create(
            new ProductRequest(
                "Áo thun", "ao-thun", null, null, null, new BigDecimal("199000"), 200,
                null, true, List.of(new VariantRequest(null, "M", "Đen", 1)), List.of()),
            "admin"));

        assertThat(thrown).isInstanceOf(InvalidCatalogRequestException.class);
        assertThat(((InvalidCatalogRequestException) thrown).getErrors()).containsKey("slug");
        verifyNoInteractions(inventoryService);
    }

    @Test
    void requiresAtLeastOneVariant() {
        Throwable thrown = catchThrowable(() -> service.create(
            new ProductRequest(
                "Áo thun", null, null, null, null, new BigDecimal("199000"), 200,
                null, true, List.of(), List.of()),
            "admin"));

        assertThat(thrown).isInstanceOf(InvalidCatalogRequestException.class);
        assertThat(((InvalidCatalogRequestException) thrown).getErrors()).containsKey("variants");
        verifyNoInteractions(productRepo);
    }

    @Test
    void purgeReportsAConflictWhenOrdersStillReferenceTheProduct() {
        when(productRepo.findDeletedById(9L)).thenReturn(Optional.of(new Product()));
        when(productRepo.hardDeleteById(9L))
            .thenThrow(new DataIntegrityViolationException("foreign key"));

        assertThatThrownBy(() -> service.purge(9L))
            .isInstanceOf(CatalogConflictException.class)
            .hasMessageContaining("orders");
    }

    @Test
    void purgeDeletesTheProductAndLetsTheDatabaseCascadeChildren() {
        when(productRepo.findDeletedById(9L)).thenReturn(Optional.of(new Product()));
        when(productRepo.hardDeleteById(9L)).thenReturn(1);

        service.purge(9L);

        verify(productRepo).hardDeleteById(9L);
        verify(variantRepo, never()).deleteAll(any());
    }

    @Test
    void purgeRemovesStoredImageFilesAfterTheRowsAreDeleted() {
        ProductImage image = new ProductImage();
        image.setObjectKey("abc.png");
        when(productRepo.findDeletedById(9L)).thenReturn(Optional.of(new Product()));
        when(imageRepo.findByProduct_IdOrderByDisplayOrderAsc(9L)).thenReturn(List.of(image));
        when(productRepo.hardDeleteById(9L)).thenReturn(1);

        service.purge(9L);

        verify(imageStorageService).deleteFilesAfterCommit(List.of("abc.png"));
    }

    @Test
    void purgeKeepsFilesWhenTheDatabaseRejectsTheDelete() {
        ProductImage image = new ProductImage();
        image.setObjectKey("abc.png");
        when(productRepo.findDeletedById(9L)).thenReturn(Optional.of(new Product()));
        when(imageRepo.findByProduct_IdOrderByDisplayOrderAsc(9L)).thenReturn(List.of(image));
        when(productRepo.hardDeleteById(9L)).thenThrow(new DataIntegrityViolationException("fk"));

        assertThatThrownBy(() -> service.purge(9L)).isInstanceOf(CatalogConflictException.class);

        verify(imageStorageService, never()).deleteFilesAfterCommit(any());
    }

    @Test
    void catalogQueryRejectsUnsupportedSortFields() {
        CatalogQueryService queryService = new CatalogQueryService(productRepo, service);

        assertThatThrownBy(() -> queryService.list(
            null, PageRequest.of(0, 10, Sort.by("dropTable"))))
            .isInstanceOf(InvalidPageRequestException.class);

        verifyNoInteractions(productRepo);
    }
}
