package com.example.webApplication.Repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import com.example.webApplication.Entity.Product;

public interface ProductRepo extends JpaRepository<Product, Long>, JpaSpecificationExecutor<Product> {

    long countByCategory_IdAndIsActiveTrue(long categoryId);

    long countByCategory_Id(long categoryId);
}
