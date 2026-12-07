package com.example.webApplication.Service;

import java.time.Instant;
import java.util.List;
import java.util.Set;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.webApplication.Dto.VoucherCardResponse;
import com.example.webApplication.Entity.User;
import com.example.webApplication.Entity.UserVoucher;
import com.example.webApplication.Entity.Voucher;
import com.example.webApplication.Exception.ResourceNotFoundException;
import com.example.webApplication.Exception.VoucherConflictException;
import com.example.webApplication.Repository.UserVoucherRepo;
import com.example.webApplication.Repository.VoucherRepo;

/** Vi voucher cua khach: xem voucher dang phat, nhan, xem phieu chua dung. */
@Service
public class VoucherWalletService {

    private static final String ALREADY_CLAIMED = "You already claimed this voucher";

    private final VoucherRepo voucherRepo;
    private final UserVoucherRepo userVoucherRepo;
    private final UserService userService;

    public VoucherWalletService(VoucherRepo voucherRepo, UserVoucherRepo userVoucherRepo,
                                UserService userService) {
        this.voucherRepo = voucherRepo;
        this.userVoucherRepo = userVoucherRepo;
        this.userService = userService;
    }

    @Transactional(readOnly = true)
    public List<VoucherCardResponse> available(String email) {
        Instant now = Instant.now();
        long userId = userService.getByEmail(email).getId();
        Set<Long> claimed = userVoucherRepo.findVoucherIdsByUserId(userId);
        return voucherRepo.findOffered(userId, now).stream()
            .map(voucher -> VoucherCardResponse.from(voucher, now, claimed.contains(voucher.getId())))
            .toList();
    }

    @Transactional(readOnly = true)
    public List<VoucherCardResponse> mine(String email) {
        Instant now = Instant.now();
        return voucherRepo.findInWallet(userService.getByEmail(email).getId()).stream()
            .map(voucher -> VoucherCardResponse.from(voucher, now, true))
            .toList();
    }

    /** Tru kho va them phieu trong cung mot transaction: loi o buoc nao thi ca hai cung hoan lai. */
    @Transactional
    public VoucherCardResponse claim(String email, long voucherId) {
        User user = userService.getByEmail(email);
        Voucher voucher = voucherRepo.findById(voucherId)
            .orElseThrow(() -> new ResourceNotFoundException("Voucher not found"));
        if (userVoucherRepo.existsByUserIdAndVoucherId(user.getId(), voucherId)) {
            throw new VoucherConflictException(ALREADY_CLAIMED);
        }

        Instant now = Instant.now();
        // Mot cau UPDATE co dieu kien: hai nguoi tranh phieu cuoi thi chi mot nguoi duoc
        if (voucherRepo.takeOneFromStock(voucherId, now) != 1) {
            throw new VoucherConflictException("Voucher is not available");
        }
        try {
            userVoucherRepo.saveAndFlush(new UserVoucher(user, voucher));
        } catch (DataIntegrityViolationException ex) {
            // Bam hai lan cung luc: kiem tra truoc lot, rang buoc UNIQUE bat lai
            throw new VoucherConflictException(ALREADY_CLAIMED);
        }
        return VoucherCardResponse.from(voucher, now, true);
    }
}
