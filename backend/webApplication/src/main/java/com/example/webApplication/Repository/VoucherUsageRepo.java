package com.example.webApplication.Repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.example.webApplication.Entity.VoucherUsage;

public interface VoucherUsageRepo extends JpaRepository<VoucherUsage, Long> {

    interface Owner {
        long getVoucherId();
        long getUserId();
    }

    /** Chi lay id, khong nap Voucher: voucher co the da bi xoa mem. */
    @Query("select u.voucher.id as voucherId, u.user.id as userId from VoucherUsage u where u.order.id = :orderId")
    Optional<Owner> findOwnerByOrderId(@Param("orderId") long orderId);

    @Modifying
    @Query("delete from VoucherUsage u where u.order.id = :orderId")
    int deleteByOrderId(@Param("orderId") long orderId);
}
