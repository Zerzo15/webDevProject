package com.example.webApplication.Repository;

import java.time.Instant;
import java.util.Set;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.example.webApplication.Entity.UserVoucher;

public interface UserVoucherRepo extends JpaRepository<UserVoucher, Long> {

    boolean existsByUserIdAndVoucherId(long userId, long voucherId);

    /** Id cac voucher khach nay da nhan, ke ca phieu da dung. */
    @Query("select u.voucher.id from UserVoucher u where u.user.id = :userId")
    Set<Long> findVoucherIdsByUserId(@Param("userId") long userId);

    /** Danh dau phieu da dung. 0 neu khach khong co phieu chua dung. */
    @Modifying
    @Query("""
        update UserVoucher u set u.usedAt = :now
        where u.user.id = :userId and u.voucher.id = :voucherId and u.usedAt is null
        """)
    int markUsed(@Param("userId") long userId, @Param("voucherId") long voucherId, @Param("now") Instant now);

    /** Tra phieu ve vi khi shop huy don. */
    @Modifying
    @Query("update UserVoucher u set u.usedAt = null where u.user.id = :userId and u.voucher.id = :voucherId")
    int markUnused(@Param("userId") long userId, @Param("voucherId") long voucherId);

    /** Con phieu chua dung hay khong. */
    boolean existsByUserIdAndVoucherIdAndUsedAtIsNull(long userId, long voucherId);
}
