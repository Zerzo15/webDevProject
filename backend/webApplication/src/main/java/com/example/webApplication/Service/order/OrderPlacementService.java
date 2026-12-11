package com.example.webApplication.Service.order;

import java.time.Instant;
import java.util.Comparator;
import java.util.regex.Pattern;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import com.example.webApplication.Dto.CartItemResponse;
import com.example.webApplication.Dto.OrderResponse;
import com.example.webApplication.Dto.PlaceOrderRequest;
import com.example.webApplication.Entity.Cart;
import com.example.webApplication.Entity.Order;
import com.example.webApplication.Entity.OrderItem;
import com.example.webApplication.Entity.OrderStatus;
import com.example.webApplication.Entity.OrderStatusHistory;
import com.example.webApplication.Entity.User;
import com.example.webApplication.Entity.Voucher;
import com.example.webApplication.Entity.VoucherUsage;
import com.example.webApplication.Event.OrderStatusChangedEvent;
import com.example.webApplication.Exception.InvalidCheckoutException;
import com.example.webApplication.Exception.PriceChangedException;
import com.example.webApplication.Exception.VoucherNotApplicableException;
import com.example.webApplication.Exception.VoucherNotApplicableException.Reason;
import com.example.webApplication.Repository.CartItemRepo;
import com.example.webApplication.Repository.CartRepo;
import com.example.webApplication.Repository.OrderItemRepo;
import com.example.webApplication.Repository.OrderRepo;
import com.example.webApplication.Repository.OrderStatusHistoryRepo;
import com.example.webApplication.Repository.ProductVariantRepo;
import com.example.webApplication.Repository.UserVoucherRepo;
import com.example.webApplication.Repository.VoucherRepo;
import com.example.webApplication.Repository.VoucherUsageRepo;
import com.example.webApplication.Service.InventoryService;
import com.example.webApplication.Service.UserService;

/** Dat hang COD. Ca ham place la MOT giao dich: loi o dau cung hoan lai het. */
@Service
public class OrderPlacementService {

    private static final Pattern PHONE = Pattern.compile("^(0|\\+84)\\d{9}$");
    private static final Pattern FINGERPRINT = Pattern.compile("^[0-9a-fA-F]{64}$");
    private static final int MAX_KEY = 64;

    private final UserService userService;
    private final CartRepo cartRepo;
    private final CartItemRepo cartItemRepo;
    private final CheckoutService checkoutService;
    private final InventoryService inventoryService;
    private final OrderRepo orderRepo;
    private final OrderItemRepo orderItemRepo;
    private final OrderStatusHistoryRepo historyRepo;
    private final ProductVariantRepo variantRepo;
    private final VoucherRepo voucherRepo;
    private final UserVoucherRepo userVoucherRepo;
    private final VoucherUsageRepo voucherUsageRepo;
    private final OrderViewService orderViews;
    private final ApplicationEventPublisher events;
    private final BankTransferConfig bankTransfer;

    public OrderPlacementService(UserService userService, CartRepo cartRepo, CartItemRepo cartItemRepo,
            CheckoutService checkoutService, InventoryService inventoryService, OrderRepo orderRepo,
            OrderItemRepo orderItemRepo, OrderStatusHistoryRepo historyRepo, ProductVariantRepo variantRepo,
            VoucherRepo voucherRepo, UserVoucherRepo userVoucherRepo, VoucherUsageRepo voucherUsageRepo,
            OrderViewService orderViews, ApplicationEventPublisher events, BankTransferConfig bankTransfer) {
        this.userService = userService;
        this.cartRepo = cartRepo;
        this.cartItemRepo = cartItemRepo;
        this.checkoutService = checkoutService;
        this.inventoryService = inventoryService;
        this.orderRepo = orderRepo;
        this.orderItemRepo = orderItemRepo;
        this.historyRepo = historyRepo;
        this.variantRepo = variantRepo;
        this.voucherRepo = voucherRepo;
        this.userVoucherRepo = userVoucherRepo;
        this.voucherUsageRepo = voucherUsageRepo;
        this.orderViews = orderViews;
        this.events = events;
        this.bankTransfer = bankTransfer;
    }

    /** created = false khi day la yeu cau gui lai: tra ve don da tao truoc do. */
    public record Placed(OrderResponse order, boolean created) {
    }

    /**
     * READ_COMMITTED: yeu cau thu hai, sau khi cho khoa gio, phai thay duoc don
     * ma yeu cau dau vua commit.
     *
     * Thu tu khoa: gio, voucher, bien the (id tang dan), roi moi chen don. Chen don truoc
     * thi khoa ngoai giu khoa doc tren voucher/bien the, hai don cung luc se deadlock.
     */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Placed place(String email, String idempotencyKey, PlaceOrderRequest request) {
        String key = requireKey(idempotencyKey);
        requireValid(request);
        String paymentMethod = PaymentMethods.normalize(request.paymentMethod());
        if (PaymentMethods.BANK_TRANSFER.equals(paymentMethod) && !bankTransfer.enabled()) {
            throw new InvalidCheckoutException("Bank transfer is not available");
        }

        User user = userService.getByEmail(email);
        Cart cart = cartRepo.lockByUserId(user.getId()).orElse(null);

        // Kem userId de hai khach trung key khong dung nhau va khong lo don cua nhau
        String storedKey = user.getId() + ":" + key;
        Order existing = orderRepo.findByIdempotencyKey(storedKey).orElse(null);
        if (existing != null) {
            return new Placed(orderViews.toResponse(existing), false);
        }

        // Kiem tra gio, ton, voucher va tinh tien; gio trong thi bao loi o day
        CheckoutService.Quote quote = checkoutService.quote(email, request.voucherId());
        OrderPricing pricing = quote.pricing();
        if (request.cartFingerprint() != null && !request.cartFingerprint().isBlank()
                && !quote.fingerprint().equals(request.cartFingerprint().trim())) {
            throw new PriceChangedException("CART_CHANGED");
        }
        if (pricing.total().compareTo(request.expectedTotal()) != 0) {
            throw new PriceChangedException();
        }

        Voucher voucher = pricing.voucher();
        if (voucher != null) {
            useVoucher(user.getId(), voucher.getId());
        }
        quote.items().stream()
            .sorted(Comparator.comparingLong(CartItemResponse::variantId))
            .forEach(item -> inventoryService.decrease(item.variantId(), item.quantity()));

        Order order = orderRepo.save(newOrder(user, storedKey, request, pricing, paymentMethod));
        for (CartItemResponse item : quote.items()) {
            OrderItem line = new OrderItem();
            line.setOrder(order);
            line.setProductVariant(variantRepo.getReferenceById(item.variantId()));
            line.setQuantity(item.quantity());
            line.setUnitPrice(item.unitPrice());   // chot gia luc dat
            orderItemRepo.save(line);
        }
        if (voucher != null) {
            voucherUsageRepo.save(new VoucherUsage(voucher, user, order));
        }

        String actor = OrderViewService.actor(email);
        historyRepo.save(new OrderStatusHistory(order, null, order.getStatus(), actor, null));
        cartItemRepo.deleteAllInCart(cart.getId());
        orderRepo.flush();
        events.publishEvent(new OrderStatusChangedEvent(order.getId(), null, order.getStatus(), actor));

        return new Placed(orderViews.toResponse(order), true);
    }

    /** Hai UPDATE co dieu kien nen mot phieu khong dung duoc hai lan. */
    private void useVoucher(long userId, long voucherId) {
        if (voucherRepo.countUse(voucherId) != 1) {
            throw new VoucherNotApplicableException(Reason.VOUCHER_USAGE_LIMIT_REACHED);
        }
        if (userVoucherRepo.markUsed(userId, voucherId, Instant.now()) != 1) {
            throw new VoucherNotApplicableException(Reason.VOUCHER_NOT_CLAIMED);
        }
    }

    private static Order newOrder(User user, String storedKey, PlaceOrderRequest request, OrderPricing pricing,
                                  String paymentMethod) {
        Order order = new Order();
        order.setUser(user);
        order.setVoucher(pricing.voucher());
        order.setStatus(OrderStatus.PENDING_CONFIRMATION);
        order.setPaymentMethod(paymentMethod);
        order.setIdempotencyKey(storedKey);
        order.setRecipientName(request.recipientName().trim());
        order.setRecipientPhone(request.phone().trim());
        order.setShippingAddressText(request.address().trim());
        order.setNote(request.note() == null || request.note().isBlank() ? null : request.note().trim());
        order.setShippingFee(pricing.shippingFee());
        order.setDiscountAmount(pricing.discountAmount());
        order.setShippingDiscount(pricing.shippingDiscount());
        order.setTotalAmount(pricing.total());
        return order;
    }

    private static String requireKey(String key) {
        if (key == null || key.isBlank() || key.length() > MAX_KEY) {
            throw new InvalidCheckoutException("Idempotency-Key header is required, at most 64 characters");
        }
        return key;
    }

    private static void requireValid(PlaceOrderRequest request) {
        if (request == null) {
            throw new InvalidCheckoutException("Order request is required");
        }
        requireText(request.recipientName(), 100, "recipientName");
        requireText(request.address(), 500, "address");
        if (request.phone() == null || !PHONE.matcher(request.phone().trim()).matches()) {
            throw new InvalidCheckoutException("phone must be a Vietnamese mobile number");
        }
        if (request.note() != null && request.note().length() > 500) {
            throw new InvalidCheckoutException("note must be at most 500 characters");
        }
        if (request.expectedTotal() == null) {
            throw new InvalidCheckoutException("expectedTotal is required");
        }
        if (request.cartFingerprint() != null
                && !FINGERPRINT.matcher(request.cartFingerprint().trim()).matches()) {
            throw new InvalidCheckoutException("cartFingerprint must be a 64-character hex string");
        }
    }

    private static void requireText(String value, int max, String name) {
        if (value == null || value.isBlank() || value.trim().length() > max) {
            throw new InvalidCheckoutException(name + " is required, at most " + max + " characters");
        }
    }
}
