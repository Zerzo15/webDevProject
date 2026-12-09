package com.example.webApplication.Repository;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.example.webApplication.Entity.Voucher;

import jakarta.persistence.LockModeType;

/**
 * Truy van thuong tu dong an voucher da xoa mem (@SQLRestriction trong Auditable).
 * Thung rac, khoi phuc, xoa han dung SQL thuan de nhin thay ban da xoa.
 */
public interface VoucherRepo extends JpaRepository<Voucher, Long>, JpaSpecificationExecutor<Voucher> {

    Optional<Voucher> findByCode(String code);

    boolean existsByCode(String code);

    boolean existsByCodeAndIdNot(String code, long id);

    /** Khoa dong khi Admin sua, de khach khong nhan chen vao giua. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select v from Voucher v where v.id = :id")
    Optional<Voucher> findForUpdateById(@Param("id") long id);

    /** Voucher dang phat: con nhan duoc, hoac khach nay da nhan (de hien "Da nhan"). */
    @Query("""
        select v from Voucher v
        where v.isActive = true and v.startDate <= :now and v.endDate >= :now
          and (v.claimedCount < v.usageLimit
               or exists (select u.id from UserVoucher u where u.voucher = v and u.user.id = :userId))
        order by v.endDate, v.id
        """)
    List<Voucher> findOffered(@Param("userId") long userId, @Param("now") Instant now);

    /** Phieu chua dung trong vi. Truy tu phia Voucher nen voucher da xoa mem tu bien mat. */
    @Query("""
        select v from Voucher v
        where exists (select u.id from UserVoucher u
                      where u.voucher = v and u.user.id = :userId and u.usedAt is null)
        order by v.endDate, v.id
        """)
    List<Voucher> findInWallet(@Param("userId") long userId);

    /** Tra ve 1 neu tru duoc mot phieu, 0 neu het kho, bi tat, ngoai han hoac da xoa. */
    @Modifying
    @Query("""
        update Voucher v set v.claimedCount = v.claimedCount + 1
        where v.id = :id and v.deletedAt is null and v.isActive = true
          and v.startDate <= :now and v.endDate >= :now
          and v.claimedCount < v.usageLimit
        """)
    int takeOneFromStock(@Param("id") long id, @Param("now") Instant now);

    String DELETED_FILTER = """
        from vouchers
        where deleted_at is not null
          and (:code is null or lower(code) like concat('%', :code, '%'))
          and (:type is null or type = :type)
          and (:active is null or is_active = :active)
          and (:validFrom is null or end_date >= :validFrom)
          and (:validTo is null or start_date <= :validTo)
          and (:minOrderFrom is null or min_order_amount >= :minOrderFrom)
          and (:minOrderTo is null or min_order_amount <= :minOrderTo)
        """;

    @Query(nativeQuery = true, value = "select * " + DELETED_FILTER
        + " order by deleted_at desc, id desc limit :limit offset :offset")
    List<Voucher> findDeleted(
        @Param("code") String code, @Param("type") String type, @Param("active") Boolean active,
        @Param("validFrom") Instant validFrom, @Param("validTo") Instant validTo,
        @Param("minOrderFrom") BigDecimal minOrderFrom, @Param("minOrderTo") BigDecimal minOrderTo,
        @Param("limit") int limit, @Param("offset") long offset);

    @Query(nativeQuery = true, value = "select count(*) " + DELETED_FILTER)
    long countDeleted(
        @Param("code") String code, @Param("type") String type, @Param("active") Boolean active,
        @Param("validFrom") Instant validFrom, @Param("validTo") Instant validTo,
        @Param("minOrderFrom") BigDecimal minOrderFrom, @Param("minOrderTo") BigDecimal minOrderTo);

    @Query(nativeQuery = true, value = "select * from vouchers where id = :id and deleted_at is not null")
    Optional<Voucher> findDeletedById(@Param("id") long id);

    /** Tinh mot luot dung khi dat hang. 0 neu voucher vua bi xoa hoac het luot. */
    @Modifying
    @Query("""
        update Voucher v set v.usedCount = v.usedCount + 1
        where v.id = :id and v.deletedAt is null and v.usedCount < v.usageLimit
        """)
    int countUse(@Param("id") long id);

    /** Tra mot luot dung. Native de chay duoc ca voi voucher da xoa mem. */
    @Modifying
    @Query(value = "update vouchers set used_count = used_count - 1 where id = :id and used_count > 0",
           nativeQuery = true)
    int returnUse(@Param("id") long id);

    /** Khoi phuc kem tra lai ma goc (ma dang bi doi thanh <ma>__deleted_<id>). */
    @Modifying
    @Query(nativeQuery = true, value = """
        update vouchers set deleted_at = null, deleted_by = null, code = :code
        where id = :id and deleted_at is not null
        """)
    int restoreDeletedById(@Param("id") long id, @Param("code") String code);

    @Modifying
    @Query(nativeQuery = true, value = "delete from vouchers where id = :id and deleted_at is not null")
    int hardDeleteDeletedById(@Param("id") long id);
}
