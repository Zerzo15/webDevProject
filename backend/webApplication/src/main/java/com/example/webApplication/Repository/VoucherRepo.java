package com.example.webApplication.Repository;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.example.webApplication.Entity.Voucher;

/**
 * Truy van thuong tu dong an voucher da xoa mem (@SQLRestriction trong Auditable).
 * Thung rac, khoi phuc, xoa han dung SQL thuan de nhin thay ban da xoa.
 */
public interface VoucherRepo extends JpaRepository<Voucher, Long>, JpaSpecificationExecutor<Voucher> {

    boolean existsByCode(String code);

    boolean existsByCodeAndIdNot(String code, long id);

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
