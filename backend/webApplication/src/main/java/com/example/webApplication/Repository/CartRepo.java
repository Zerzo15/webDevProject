package com.example.webApplication.Repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import jakarta.persistence.LockModeType;

import com.example.webApplication.Entity.Cart;

public interface CartRepo extends JpaRepository<Cart, Long> {
    Optional<Cart> findByUser_Id(long userId);

    /** Khoa gio khi dat hang: yeu cau thu hai cua cung khach phai cho yeu cau dau xong. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from Cart c where c.user.id = :userId")
    Optional<Cart> lockByUserId(@Param("userId") long userId);
}
