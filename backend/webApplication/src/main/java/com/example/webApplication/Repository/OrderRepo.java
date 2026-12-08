package com.example.webApplication.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.example.webApplication.Entity.Order;
import com.example.webApplication.Entity.OrderStatus;

import jakarta.persistence.LockModeType;

public interface OrderRepo extends JpaRepository<Order, Long>, JpaSpecificationExecutor<Order> {

    Optional<Order> findByIdempotencyKey(String idempotencyKey);

    Page<Order> findByUser_Id(long userId, Pageable pageable);

    Page<Order> findByUser_IdAndStatus(long userId, OrderStatus status, Pageable pageable);

    /** Loc theo chu don ngay trong truy van, de khong xem duoc don nguoi khac. */
    Optional<Order> findByIdAndUser_Id(long id, long userId);

    /** Chi hoi co phai don cua khach nay khong, khong nap don vao bo nho. */
    boolean existsByIdAndUser_Id(long id, long userId);

    /** Khoa don khi doi trang thai, de hai nguoi khong cung huy va cong kho hai lan. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select o from Order o where o.id = :id")
    Optional<Order> lockById(@Param("id") long id);

    /** SQL thuan: voucher da xoa mem van phai hien tren don cu. */
    @Query(nativeQuery = true, value = """
        select v.code from orders o join vouchers v on v.id = o.voucher_id where o.id = :orderId
        """)
    Optional<String> findVoucherCode(@Param("orderId") long orderId);

    /** SQL thuan: tai khoan da xoa mem van phai hien tren don cu. */
    @Query(nativeQuery = true, value = """
        select o.id as orderId, u.email as email
        from orders o join users u on u.id = o.user_id where o.id in (:orderIds)
        """)
    List<OrderOwner> findOwners(@Param("orderIds") Collection<Long> orderIds);

    /** locate thay cho like, de dau _ va % trong tu khoa khong thanh ky tu dai dien. */
    @Query(nativeQuery = true, value = "select id from users where locate(:keyword, email) > 0")
    List<Long> findUserIdsByEmail(@Param("keyword") String keyword);

    interface OrderOwner {
        long getOrderId();
        String getEmail();
    }
}
