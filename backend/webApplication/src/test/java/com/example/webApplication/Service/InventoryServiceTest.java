package com.example.webApplication.Service;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;

import com.example.webApplication.Exception.InsufficientStockException;
import com.example.webApplication.Exception.ResourceNotFoundException;
import com.example.webApplication.Repository.ProductVariantRepo;

import jakarta.persistence.EntityManager;

/** Test khong can database: kiem tra dau vao va cach doc ket qua UPDATE. */
class InventoryServiceTest {

    private final ProductVariantRepo repo = mock(ProductVariantRepo.class);
    private final EntityManager entityManager = mock(EntityManager.class);
    private final InventoryService service = new InventoryServiceImpl(repo, entityManager);

    @Test
    void rejectsZeroOrNegativeQuantity() {
        assertThrows(IllegalArgumentException.class, () -> service.decrease(1, 0));
        assertThrows(IllegalArgumentException.class, () -> service.decrease(1, -3));
        assertThrows(IllegalArgumentException.class, () -> service.restore(1, 0));
        assertThrows(IllegalArgumentException.class, () -> service.restore(1, -3));
        assertThrows(IllegalArgumentException.class, () -> service.initStock(1, -1));
        verifyNoInteractions(repo);
    }

    @Test
    void noRowUpdatedForExistingVariantMeansNotEnoughStock() {
        when(repo.decreaseStock(1, 2)).thenReturn(0);
        when(repo.existsById(1L)).thenReturn(true);

        assertThrows(InsufficientStockException.class, () -> service.decrease(1, 2));
    }

    @Test
    void unknownVariantIsNotFound() {
        when(repo.decreaseStock(anyLong(), anyInt())).thenReturn(0);
        when(repo.existsById(9L)).thenReturn(false);

        assertThrows(ResourceNotFoundException.class, () -> service.decrease(9, 1));
        assertThrows(ResourceNotFoundException.class, () -> service.restore(9, 1));
        assertThrows(ResourceNotFoundException.class, () -> service.initStock(9, 1));
    }

    @Test
    void successfulDecreaseDoesNotQueryExistence() {
        when(repo.decreaseStock(1, 1)).thenReturn(1);

        service.decrease(1, 1);

        verify(repo, never()).existsById(1L);
    }
}
