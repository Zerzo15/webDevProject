package com.example.webApplication.Repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import com.example.webApplication.Entity.Product;

public interface ProductRepo extends JpaRepository<Product, Long>, JpaSpecificationExecutor<Product> {

    /** Gia thap nhat va cao nhat cua san pham dang ban: mot dong [min, max], null neu chua co san pham. */
    @Query("select min(p.basePrice), max(p.basePrice) from Product p where p.isActive = true")
    List<Object[]> findActivePriceRange();

    boolean existsBySlugIgnoreCase(String slug);

    boolean existsBySlugIgnoreCaseAndIdNot(String slug, long id);

    Optional<Product> findBySlugIgnoreCase(String slug);

    long countByCategory_IdAndIsActiveTrue(long categoryId);

    long countByCategory_Id(long categoryId);

    /** Counts every row in the category, including soft-deleted products. */
    @Query(value = "SELECT COUNT(*) FROM products WHERE category_id = :categoryId", nativeQuery = true)
    long countAllByCategoryIdIncludingDeleted(@Param("categoryId") Long categoryId);

    /** Trash listing: soft-deleted rows are hidden by @SQLRestriction, so use native SQL. */
    @Query(value = """
        SELECT * FROM products
        WHERE deleted_at IS NOT NULL
          AND (:keyword IS NULL OR
               LOWER(name) LIKE CONCAT('%', :keyword, '%') OR
               LOWER(slug) LIKE CONCAT('%', :keyword, '%') OR
               LOWER(brand) LIKE CONCAT('%', :keyword, '%'))
        ORDER BY deleted_at DESC
        """, nativeQuery = true)
    List<Product> findDeletedProducts(@Param("keyword") String keyword);

    @Query(value = """
        SELECT * FROM products
        WHERE id = :id AND deleted_at IS NOT NULL
        """, nativeQuery = true)
    Optional<Product> findDeletedById(@Param("id") Long id);

    @Modifying
    @Transactional
    @Query(value = """
        UPDATE products
        SET deleted_at = NULL, deleted_by = NULL
        WHERE id = :id AND deleted_at IS NOT NULL
        """, nativeQuery = true)
    int restoreDeletedById(@Param("id") Long id);

    @Modifying
    @Transactional
    @Query(value = "DELETE FROM products WHERE id = :id", nativeQuery = true)
    int hardDeleteById(@Param("id") Long id);
}
