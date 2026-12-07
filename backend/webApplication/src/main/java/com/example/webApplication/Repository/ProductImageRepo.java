package com.example.webApplication.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.example.webApplication.Entity.ProductImage;

public interface ProductImageRepo extends JpaRepository<ProductImage, Long> {

    List<ProductImage> findByProduct_IdOrderByDisplayOrderAsc(long productId);

    List<ProductImage> findByProduct_IdInOrderByDisplayOrderAsc(Collection<Long> productIds);

    Optional<ProductImage> findFirstByProduct_IdAndPrimaryTrueOrderByDisplayOrderAsc(long productId);

    long countByProduct_Id(long productId);
}
