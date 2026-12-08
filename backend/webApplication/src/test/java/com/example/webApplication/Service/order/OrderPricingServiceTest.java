package com.example.webApplication.Service.order;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;

import com.example.webApplication.Entity.Voucher;
import com.example.webApplication.Entity.VoucherType;
import com.example.webApplication.Exception.ResourceNotFoundException;
import com.example.webApplication.Exception.VoucherNotApplicableException;
import com.example.webApplication.Repository.UserVoucherRepo;
import com.example.webApplication.Repository.VoucherRepo;
import com.example.webApplication.Service.discount.FixedAmountDiscountPolicy;
import com.example.webApplication.Service.discount.FreeShipDiscountPolicy;
import com.example.webApplication.Service.discount.PercentDiscountPolicy;
import com.example.webApplication.Service.discount.VoucherCalculator;

/** Tinh tien don hang; repository gia nen khong can database. */
class OrderPricingServiceTest {

    private static final long USER = 7;

    private final VoucherRepo voucherRepo = mock(VoucherRepo.class);
    private final UserVoucherRepo userVoucherRepo = mock(UserVoucherRepo.class);
    private final OrderPricingService service = new OrderPricingService(
        voucherRepo, userVoucherRepo,
        new VoucherCalculator(List.of(
            new PercentDiscountPolicy(), new FixedAmountDiscountPolicy(), new FreeShipDiscountPolicy())),
        new FlatShippingFeePolicy(new BigDecimal("30000")));

    @Test
    void withoutVoucherAddsTheShippingFee() {
        assertPricing(service.price(USER, money("200000"), null), "0", "0", "230000");
        assertPricing(service.price(USER, money("200000"), "  "), "0", "0", "230000");
    }

    @Test
    void percentIsCappedByMaxDiscount() {
        Voucher voucher = claimed("SALE", VoucherType.PERCENT, "50");
        voucher.setMaxDiscountAmount(money("40000"));

        assertPricing(service.price(USER, money("200000"), "SALE"), "40000", "0", "190000");
    }

    @Test
    void fixedAmountNeverExceedsSubtotalAndShippingIsStillCharged() {
        claimed("BIG", VoucherType.FIXED_AMOUNT, "500000");

        assertPricing(service.price(USER, money("200000"), "BIG"), "200000", "0", "30000");
    }

    @Test
    void freeShipRemovesTheShippingFee() {
        claimed("SHIP", VoucherType.FREESHIP, "0");

        assertPricing(service.price(USER, money("200000"), " ship "), "0", "30000", "200000");
    }

    @Test
    void unclaimedVoucherIsRejected() {
        claimed("SALE", VoucherType.PERCENT, "10");

        assertThatThrownBy(() -> service.price(USER + 1, money("200000"), "SALE"))
            .isInstanceOf(VoucherNotApplicableException.class)
            .hasMessage("VOUCHER_NOT_CLAIMED");
    }

    @Test
    void unknownCodeIsNotFound() {
        assertThatThrownBy(() -> service.price(USER, money("200000"), "NOPE"))
            .isInstanceOf(ResourceNotFoundException.class);
    }

    /** Voucher ma nguoi dung USER da nhan va chua dung. */
    private Voucher claimed(String code, VoucherType type, String value) {
        Voucher voucher = new Voucher();
        voucher.setId(1);
        voucher.setCode(code);
        voucher.setType(type);
        voucher.setDiscountValue(money(value));
        voucher.setStartDate(Instant.now().minusSeconds(3600));
        voucher.setEndDate(Instant.now().plusSeconds(3600));
        when(voucherRepo.findByCode(code)).thenReturn(Optional.of(voucher));
        when(userVoucherRepo.existsByUserIdAndVoucherIdAndUsedAtIsNull(USER, 1)).thenReturn(true);
        return voucher;
    }

    private static void assertPricing(OrderPricing pricing, String discount, String shippingDiscount, String total) {
        assertThat(pricing.discountAmount()).isEqualByComparingTo(discount);
        assertThat(pricing.shippingDiscount()).isEqualByComparingTo(shippingDiscount);
        assertThat(pricing.total()).isEqualByComparingTo(total);
    }

    private static BigDecimal money(String value) {
        return new BigDecimal(value);
    }
}
