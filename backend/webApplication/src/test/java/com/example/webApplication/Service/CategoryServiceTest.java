package com.example.webApplication.Service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.example.webApplication.Dto.CategoryRequest;
import com.example.webApplication.Dto.CategoryResponse;
import com.example.webApplication.Entity.Category;
import com.example.webApplication.Exception.CatalogConflictException;
import com.example.webApplication.Exception.InvalidCatalogRequestException;
import com.example.webApplication.Repository.CategoryRepo;
import com.example.webApplication.Repository.ProductRepo;

@ExtendWith(MockitoExtension.class)
class CategoryServiceTest {

    @Mock
    private CategoryRepo categoryRepo;

    @Mock
    private ProductRepo productRepo;

    private CategoryService service;

    @BeforeEach
    void setUp() {
        service = new CategoryService(categoryRepo, productRepo);
    }

    @Test
    void rejectsBlankNameAndReportsTheField() {
        Throwable thrown = catchThrowable(() -> service.create(
            new CategoryRequest("   ", null, null, null, null, true), "admin"));

        assertThat(thrown).isInstanceOf(InvalidCatalogRequestException.class);
        assertThat(((InvalidCatalogRequestException) thrown).getErrors()).containsKey("name");
        verifyNoInteractions(categoryRepo);
    }

    @Test
    void derivesSlugFromVietnameseNameAndStripsHtmlFromDescription() {
        when(categoryRepo.saveAndFlush(any(Category.class)))
            .thenAnswer(invocation -> invocation.getArgument(0));

        CategoryResponse response = service.create(
            new CategoryRequest("Áo Thun Nam", null, "<b>Mô tả</b>", null, 0, true), "admin");

        assertThat(response.slug()).isEqualTo("ao-thun-nam");
        assertThat(response.description()).isEqualTo("Mô tả");
        assertThat(response.active()).isTrue();
    }

    @Test
    void rejectsDuplicateSlugAsAFieldError() {
        when(categoryRepo.existsBySlugIgnoreCase("ao-thun")).thenReturn(true);

        Throwable thrown = catchThrowable(() -> service.create(
            new CategoryRequest("Áo thun", "ao-thun", null, null, 0, true), "admin"));

        assertThat(thrown).isInstanceOf(InvalidCatalogRequestException.class);
        assertThat(((InvalidCatalogRequestException) thrown).getErrors()).containsKey("slug");
    }

    @Test
    void refusesToMakeACategoryItsOwnAncestor() {
        Category root = category(1L);
        Category child = category(2L);
        child.setParent(root);
        root.setParent(child);

        when(categoryRepo.findById(1L)).thenReturn(Optional.of(root));
        when(categoryRepo.findById(2L)).thenReturn(Optional.of(child));

        Throwable thrown = catchThrowable(() -> service.update(
            1L,
            new CategoryRequest("Danh mục gốc", "danh-muc-goc", null, 2L, 0, true)));

        assertThat(thrown).isInstanceOf(InvalidCatalogRequestException.class);
        assertThat(((InvalidCatalogRequestException) thrown).getErrors()).containsKey("parentId");
    }

    @Test
    void refusesSoftDeleteWhileActiveProductsExist() {
        when(categoryRepo.findById(3L)).thenReturn(Optional.of(category(3L)));
        when(productRepo.countByCategory_IdAndIsActiveTrue(3L)).thenReturn(2L);

        assertThatThrownBy(() -> service.softDelete(3L, "admin"))
            .isInstanceOf(CatalogConflictException.class)
            .hasMessageContaining("active products");
    }

    @Test
    void refusesPermanentDeleteWhileProductsStillReferenceTheCategory() {
        when(categoryRepo.findDeletedById(4L)).thenReturn(Optional.of(category(4L)));
        when(productRepo.countAllByCategoryIdIncludingDeleted(4L)).thenReturn(1L);

        assertThatThrownBy(() -> service.purge(4L))
            .isInstanceOf(CatalogConflictException.class);

        verify(categoryRepo, never()).hardDeleteById(anyLong());
    }

    @Test
    void refusesPermanentDeleteWhileOnlyTrashedProductsReferenceTheCategory() {
        when(categoryRepo.findDeletedById(5L)).thenReturn(Optional.of(category(5L)));
        when(productRepo.countAllByCategoryIdIncludingDeleted(5L)).thenReturn(2L);

        assertThatThrownBy(() -> service.purge(5L))
            .isInstanceOf(CatalogConflictException.class);

        verify(categoryRepo, never()).hardDeleteById(anyLong());
    }

    private Category category(long id) {
        Category category = new Category();
        category.setId(id);
        category.setName("Danh mục " + id);
        category.setSlug("danh-muc-" + id);
        category.setActive(true);
        return category;
    }
}
