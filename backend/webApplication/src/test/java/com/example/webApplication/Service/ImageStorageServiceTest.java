package com.example.webApplication.Service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;

import com.example.webApplication.Dto.ProductImageResponse;
import com.example.webApplication.Entity.Product;
import com.example.webApplication.Entity.ProductImage;
import com.example.webApplication.Exception.InvalidCatalogRequestException;
import com.example.webApplication.Repository.ProductImageRepo;
import com.example.webApplication.Repository.ProductRepo;

@ExtendWith(MockitoExtension.class)
class ImageStorageServiceTest {

    private static final byte[] REAL_PNG = {
        (byte) 0x89, 'P', 'N', 'G', (byte) 0x0D, (byte) 0x0A, (byte) 0x1A, (byte) 0x0A,
        0, 0, 0, 0
    };

    @Mock
    private ProductRepo productRepo;

    @Mock
    private ProductImageRepo imageRepo;

    @TempDir
    private Path uploadDirectory;

    private ImageStorageService service;

    @BeforeEach
    void setUp() {
        service = new ImageStorageService(productRepo, imageRepo, uploadDirectory.toString());
    }

    @Test
    void sniffsImageTypesFromBytes() {
        assertThat(ImageStorageService.detectContentType(REAL_PNG)).isEqualTo("image/png");
        assertThat(ImageStorageService.detectContentType(
            new byte[] {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, 0})).isEqualTo("image/jpeg");
        assertThat(ImageStorageService.detectContentType(
            new byte[] {'R', 'I', 'F', 'F', 0, 0, 0, 0, 'W', 'E', 'B', 'P'})).isEqualTo("image/webp");
        assertThat(ImageStorageService.detectContentType("hello".getBytes())).isNull();
    }

    @Test
    void rejectsAFileThatClaimsToBePngButIsNotAnImage() {
        when(productRepo.findById(1L)).thenReturn(Optional.of(product(1L)));
        MockMultipartFile fake = new MockMultipartFile(
            "file", "fake.png", "image/png", "definitely not a png".getBytes());

        Throwable thrown = catchThrowable(() -> service.store(1L, fake, "admin"));

        assertThat(thrown).isInstanceOf(InvalidCatalogRequestException.class);
        assertThat(((InvalidCatalogRequestException) thrown).getErrors()).containsKey("file");
        verifyNoInteractions(imageRepo);
    }

    @Test
    void storesARealImageWithAGeneratedNameAndPrimaryFlag() throws Exception {
        when(productRepo.findById(1L)).thenReturn(Optional.of(product(1L)));
        when(imageRepo.countByProduct_Id(1L)).thenReturn(0L);
        when(imageRepo.saveAndFlush(any(ProductImage.class))).thenAnswer(invocation -> {
            ProductImage image = invocation.getArgument(0);
            image.setId(50L);
            return image;
        });
        MockMultipartFile png = new MockMultipartFile(
            "file", "../../evil name.png", "image/png", REAL_PNG);

        ProductImageResponse response = service.store(1L, png, "admin");

        assertThat(response.contentType()).isEqualTo("image/png");
        assertThat(response.imageUrl()).startsWith("/uploads/");
        assertThat(response.primary()).isTrue();
        assertThat(response.originalFilename()).isEqualTo("evil_name.png");
        try (var files = Files.list(uploadDirectory)) {
            assertThat(files.count()).isEqualTo(1);
        }
    }

    @Test
    void rejectsFilesLargerThanTwoMegabytes() {
        when(productRepo.findById(1L)).thenReturn(Optional.of(product(1L)));
        byte[] tooLarge = new byte[(int) ImageStorageService.MAX_IMAGE_BYTES + 1];
        MockMultipartFile big = new MockMultipartFile(
            "file", "big.png", "image/png", tooLarge);

        assertThatThrownBy(() -> service.store(1L, big, "admin"))
            .isInstanceOf(InvalidCatalogRequestException.class)
            .hasMessageContaining("2 MB");
    }

    @Test
    void reorderAssignsDisplayOrderFollowingTheRequestedIds() {
        Product product = product(1L);
        ProductImage first = image(10L, product, 0);
        ProductImage second = image(11L, product, 1);
        when(productRepo.findById(1L)).thenReturn(Optional.of(product));
        when(imageRepo.findByProduct_IdOrderByDisplayOrderAsc(1L)).thenReturn(List.of(first, second));

        List<ProductImageResponse> result = service.reorder(1L, List.of(11L, 10L));

        assertThat(result).extracting(ProductImageResponse::id).containsExactly(11L, 10L);
        assertThat(second.getDisplayOrder()).isZero();
        assertThat(first.getDisplayOrder()).isEqualTo(1);
    }

    @Test
    void reorderRejectsAListThatDoesNotMatchTheProductsImages() {
        Product product = product(1L);
        when(productRepo.findById(1L)).thenReturn(Optional.of(product));
        when(imageRepo.findByProduct_IdOrderByDisplayOrderAsc(1L))
            .thenReturn(List.of(image(10L, product, 0), image(11L, product, 1)));

        assertThatThrownBy(() -> service.reorder(1L, List.of(10L)))
            .isInstanceOf(InvalidCatalogRequestException.class);
        assertThatThrownBy(() -> service.reorder(1L, List.of(10L, 99L)))
            .isInstanceOf(InvalidCatalogRequestException.class);
    }

    private ProductImage image(long id, Product product, int order) {
        ProductImage image = new ProductImage();
        image.setId(id);
        image.setProduct(product);
        image.setDisplayOrder(order);
        image.setSizeBytes(1L);
        return image;
    }

    private Product product(long id) {
        Product product = new Product();
        product.setId(id);
        product.setName("Áo thun");
        product.setSlug("ao-thun");
        return product;
    }
}
