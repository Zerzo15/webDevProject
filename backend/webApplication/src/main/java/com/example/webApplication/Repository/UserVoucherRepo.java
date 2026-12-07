package com.example.webApplication.Repository;

import org.springframework.data.jpa.repository.JpaRepository;

import com.example.webApplication.Entity.UserVoucher;

public interface UserVoucherRepo extends JpaRepository<UserVoucher, Long> {

    boolean existsByUserIdAndVoucherId(long userId, long voucherId);
}
