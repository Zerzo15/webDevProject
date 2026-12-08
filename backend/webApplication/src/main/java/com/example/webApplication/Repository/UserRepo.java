package com.example.webApplication.Repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import com.example.webApplication.Entity.AccountStatus;
import com.example.webApplication.Entity.User;
import com.example.webApplication.Entity.UserRoleStatus;

public interface UserRepo extends JpaRepository<User, Long>{
    boolean existsByEmail(String email);

    boolean existsByPhone(String phone);

    @Query(value = """
        SELECT COUNT(*) > 0 FROM users
        WHERE email = :email OR phone = :phone
        """, nativeQuery = true)
    long countAnyByEmailOrPhone(@Param("email") String email, @Param("phone") String phone);

    boolean existsByPhoneAndIdNot(String phone, Long id);

    Optional<User> findById(Long id);

    Optional<User> findByEmail(String email);
    
    Optional<User> findByEmailOrPhone(String email, String phone);

    long countByRoleAndAccountStatusAndDeletedAtIsNull(
        UserRoleStatus role,
        AccountStatus accountStatus
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT u FROM User u WHERE u.role = :role AND u.accountStatus = :accountStatus")
    List<User> lockByRoleAndAccountStatus(
        @Param("role") UserRoleStatus role,
        @Param("accountStatus") AccountStatus accountStatus
    );

    @Query(value = """
        SELECT * FROM users
        WHERE deleted_at IS NOT NULL
          AND (:keyword IS NULL OR
               LOWER(email) LIKE CONCAT('%', :keyword, '%') OR
               LOWER(phone) LIKE CONCAT('%', :keyword, '%') OR
               LOWER(full_name) LIKE CONCAT('%', :keyword, '%'))
          AND (:role IS NULL OR role = :role)
          AND (:accountStatus IS NULL OR account_status = :accountStatus)
          AND (:emailVerified IS NULL OR email_verified = :emailVerified)
          AND (:createdFrom IS NULL OR created_at >= :createdFrom)
          AND (:createdTo IS NULL OR created_at < :createdTo)
        ORDER BY created_at DESC
        """, nativeQuery = true)
    List<User> findDeletedUsers(
        @Param("keyword") String keyword,
        @Param("role") String role,
        @Param("accountStatus") String accountStatus,
        @Param("emailVerified") Boolean emailVerified,
        @Param("createdFrom") Instant createdFrom,
        @Param("createdTo") Instant createdTo
    );

    @Query(value = """
        SELECT * FROM users
        WHERE id = :id AND deleted_at IS NOT NULL
        """, nativeQuery = true)
    Optional<User> findDeletedById(@Param("id") Long id);

    @Modifying
    @Transactional
    @Query(value = """
        UPDATE users
        SET deleted_at = NULL, deleted_by = NULL, account_status = 'ACTIVE'
        WHERE id = :id AND deleted_at IS NOT NULL
        """, nativeQuery = true)
    int restoreDeletedById(@Param("id") Long id);

    @Modifying
    @Transactional
    @Query(value = "DELETE FROM users WHERE id = :id", nativeQuery = true)
    int hardDeleteById(@Param("id") Long id);
}
