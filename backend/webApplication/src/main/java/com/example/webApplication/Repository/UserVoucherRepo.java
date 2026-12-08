package com.example.webApplication.Repository;

import java.util.Set;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.example.webApplication.Entity.UserVoucher;

public interface UserVoucherRepo extends JpaRepository<UserVoucher, Long> {

    boolean existsByUserIdAndVoucherId(long userId, long voucherId);

    /** Id cac voucher khach nay da nhan, ke ca phieu da dung. */
    @Query("select u.voucher.id from UserVoucher u where u.user.id = :userId")
    Set<Long> findVoucherIdsByUserId(@Param("userId") long userId);

    /** Con phieu chua dung hay khong. */
    boolean existsByUserIdAndVoucherIdAndUsedAtIsNull(long userId, long voucherId);
}
