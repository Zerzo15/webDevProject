package com.example.webApplication.Service.order;

import java.math.BigDecimal;
import java.util.Locale;

import org.springframework.stereotype.Service;

import com.example.webApplication.Entity.Voucher;
import com.example.webApplication.Exception.ResourceNotFoundException;
import com.example.webApplication.Exception.VoucherNotApplicableException;
import com.example.webApplication.Exception.VoucherNotApplicableException.Reason;
import com.example.webApplication.Repository.UserVoucherRepo;
import com.example.webApplication.Repository.VoucherRepo;
import com.example.webApplication.Service.discount.DiscountResult;
import com.example.webApplication.Service.discount.VoucherCalculator;

/**
 * Tinh tien mot don: phi ship va giam gia. Xem truoc va dat hang dung chung
 * de hai noi khong ra hai so khac nhau. Chi doc, khong ghi database.
 */
@Service
public class OrderPricingService {

    private final VoucherRepo voucherRepo;
    private final UserVoucherRepo userVoucherRepo;
    private final VoucherCalculator voucherCalculator;
    private final ShippingFeePolicy shippingFeePolicy;

    public OrderPricingService(VoucherRepo voucherRepo, UserVoucherRepo userVoucherRepo,
                               VoucherCalculator voucherCalculator, ShippingFeePolicy shippingFeePolicy) {
        this.voucherRepo = voucherRepo;
        this.userVoucherRepo = userVoucherRepo;
        this.voucherCalculator = voucherCalculator;
        this.shippingFeePolicy = shippingFeePolicy;
    }

    /** voucherCode co the null hoac rong. Khach chi dung duoc voucher da nhan va chua dung. */
    public OrderPricing price(long userId, BigDecimal subtotal, String voucherCode) {
        BigDecimal shippingFee = shippingFeePolicy.feeFor(subtotal);
        if (voucherCode == null || voucherCode.isBlank()) {
            return new OrderPricing(subtotal, shippingFee, null, BigDecimal.ZERO, BigDecimal.ZERO);
        }

        Voucher voucher = voucherRepo.findByCode(voucherCode.trim().toUpperCase(Locale.ROOT))
            .orElseThrow(() -> new ResourceNotFoundException("Voucher not found"));
        if (!userVoucherRepo.existsByUserIdAndVoucherIdAndUsedAtIsNull(userId, voucher.getId())) {
            throw new VoucherNotApplicableException(Reason.VOUCHER_NOT_CLAIMED);
        }
        DiscountResult discount = voucherCalculator.calculate(voucher, subtotal, shippingFee);
        return new OrderPricing(subtotal, shippingFee, voucher,
            discount.discountAmount(), discount.shippingDiscount());
    }
}
