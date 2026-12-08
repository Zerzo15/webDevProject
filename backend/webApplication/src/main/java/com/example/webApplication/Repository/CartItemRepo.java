package com.example.webApplication.Repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.example.webApplication.Dto.CartLineRow;
import com.example.webApplication.Dto.CartProductRow;
import com.example.webApplication.Entity.CartItem;

/**
 * Hai truy van doc san pham viet bang SQL thuan: @SQLRestriction an san pham da xoa mem,
 * keo theo Hibernate khong nap duoc ca bien the, trong khi gio hang van phai hien mon do.
 */
public interface CartItemRepo extends JpaRepository<CartItem, Long> {

    String PRODUCT_COLUMNS = """
        v.id as variantId, p.id as productId, p.name as productName,
        v.size as size, v.color as color, p.base_price as unitPrice,
        v.stock_quantity as stock,
        case when p.is_active = 1 and p.deleted_at is null then 1 else 0 end as onSale
        """;

    @Query(nativeQuery = true, value = "select ci.id as itemId, ci.quantity as quantity, " + PRODUCT_COLUMNS + """
        from cart_items ci
        join product_variants v on v.id = ci.product_variant_id
        join products p on p.id = v.product_id
        where ci.cart_id = :cartId and ci.deleted_at is null
        order by ci.id
        """)
    List<CartLineRow> findLines(@Param("cartId") long cartId);

    @Query(nativeQuery = true, value = "select " + PRODUCT_COLUMNS + """
        from product_variants v
        join products p on p.id = v.product_id
        where v.id = :variantId
        """)
    Optional<CartProductRow> findProductByVariantId(@Param("variantId") long variantId);

    /** Xoa ca gio sau khi dat hang. */
    @Modifying
    @Query("delete from CartItem i where i.cart.id = :cartId")
    void deleteAllInCart(@Param("cartId") long cartId);

    Optional<CartItem> findByCart_IdAndProductVariant_Id(long cartId, long variantId);

    /** Loc theo chu gio ngay trong truy van, de khong dung duoc vao gio nguoi khac. */
    Optional<CartItem> findByIdAndCart_User_Id(long id, long userId);
}
