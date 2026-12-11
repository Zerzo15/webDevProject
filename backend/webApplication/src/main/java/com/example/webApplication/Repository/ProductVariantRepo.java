package com.example.webApplication.Repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.example.webApplication.Entity.ProductVariant;

/**
 * Cac cau UPDATE doi ton kho. Cau UPDATE viet tay khong tu tang @Version,
 * nen moi cau phai tu cong version.
 *
 * flushAutomatically: ghi cac thay doi dang cho xuong database truoc khi UPDATE.
 */
public interface ProductVariantRepo extends JpaRepository<ProductVariant, Long> {

    /** Cac size dang co o san pham dang ban (san pham da xoa mem bi @SQLRestriction loai). */
    @Query("""
        select distinct v.size from ProductVariant v
        where v.product.isActive = true and v.size is not null and v.size <> ''
        """)
    List<String> findDistinctSizesOfActiveProducts();

    /** Cac mau dang co o san pham dang ban. */
    @Query("""
        select distinct v.color from ProductVariant v
        where v.product.isActive = true and v.color is not null and v.color <> ''
        order by v.color
        """)
    List<String> findDistinctColorsOfActiveProducts();

    /** Kiem tra va tru trong CUNG mot cau lenh. Tra ve 0 neu khong du hang hoac khong co bien the. */
    @Modifying(flushAutomatically = true)
    @Query("""
        update ProductVariant v
        set v.stockQuantity = v.stockQuantity - :quantity, v.version = v.version + 1
        where v.id = :id and v.stockQuantity >= :quantity
        """)
    int decreaseStock(@Param("id") long id, @Param("quantity") int quantity);

    @Modifying(flushAutomatically = true)
    @Query("""
        update ProductVariant v
        set v.stockQuantity = v.stockQuantity + :quantity, v.version = v.version + 1
        where v.id = :id
        """)
    int increaseStock(@Param("id") long id, @Param("quantity") int quantity);

    @Modifying(flushAutomatically = true)
    @Query("""
        update ProductVariant v
        set v.stockQuantity = :quantity, v.version = v.version + 1
        where v.id = :id
        """)
    int setStock(@Param("id") long id, @Param("quantity") int quantity);

    /** delta am la bot. Tra ve 0 neu ket qua se am hoac khong co bien the. */
    @Modifying(flushAutomatically = true)
    @Query("""
        update ProductVariant v
        set v.stockQuantity = v.stockQuantity + :delta, v.version = v.version + 1
        where v.id = :id and v.stockQuantity + :delta >= 0
        """)
    int adjustStock(@Param("id") long id, @Param("delta") int delta);

    /** Chi doc con so, khong nap bien the va san pham. */
    @Query("select v.stockQuantity from ProductVariant v where v.id = :id")
    int findStock(@Param("id") long id);

    java.util.List<ProductVariant> findByProduct_IdOrderBySizeAscColorAsc(long productId);

    java.util.List<ProductVariant> findByProduct_IdIn(java.util.Collection<Long> productIds);

    long countByProduct_Id(long productId);
}
