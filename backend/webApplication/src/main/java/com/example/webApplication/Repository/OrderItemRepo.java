package com.example.webApplication.Repository;

import java.util.Collection;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.example.webApplication.Dto.OrderLineRow;
import com.example.webApplication.Entity.OrderItem;

/**
 * Doc dong don bang SQL thuan: OrderItem nap kem bien the, ma san pham da xoa mem
 * bi @SQLRestriction an nen don cu se khong mo duoc.
 */
public interface OrderItemRepo extends JpaRepository<OrderItem, Long> {

    @Query(nativeQuery = true, value = """
        select i.product_variant_id as variantId, p.name as productName, v.size as size, v.color as color,
               i.unit_price as unitPrice, i.quantity as quantity
        from order_items i
        join product_variants v on v.id = i.product_variant_id
        join products p on p.id = v.product_id
        where i.order_id = :orderId
        order by i.product_variant_id
        """)
    List<OrderLineRow> findLines(@Param("orderId") long orderId);

    /** Tong so luong cua tung don, mot truy van cho ca trang. */
    @Query(nativeQuery = true, value = """
        select order_id as orderId, sum(quantity) as quantity
        from order_items where order_id in (:orderIds) group by order_id
        """)
    List<ItemCount> countItems(@Param("orderIds") Collection<Long> orderIds);

    interface ItemCount {
        long getOrderId();
        long getQuantity();
    }
}
