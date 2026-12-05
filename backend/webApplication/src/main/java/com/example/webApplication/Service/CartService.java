package com.example.webApplication.Service;

import java.math.BigDecimal;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.webApplication.Dto.CartItemResponse;
import com.example.webApplication.Dto.CartItemStatus;
import com.example.webApplication.Dto.CartResponse;
import com.example.webApplication.Entity.Cart;
import com.example.webApplication.Entity.CartItem;
import com.example.webApplication.Entity.User;
import com.example.webApplication.Exception.InsufficientStockException;
import com.example.webApplication.Exception.InvalidCartRequestException;
import com.example.webApplication.Exception.ProductUnavailableException;
import com.example.webApplication.Exception.ResourceNotFoundException;
import com.example.webApplication.Repository.CartItemRepo;
import com.example.webApplication.Repository.CartLineView;
import com.example.webApplication.Repository.CartProductView;
import com.example.webApplication.Repository.CartRepo;
import com.example.webApplication.Repository.ProductVariantRepo;
import com.example.webApplication.Repository.UserRepo;

/**
 * Gio hang cua nguoi dang dang nhap. Chu gio luon lay tu email trong token,
 * khong nhan userId tu client. Gio hang KHONG tru kho; chi dat hang moi tru.
 */
@Service
@Transactional
public class CartService {

    private final CartRepo cartRepo;
    private final CartItemRepo itemRepo;
    private final ProductVariantRepo variantRepo;
    private final UserRepo userRepo;

    public CartService(CartRepo cartRepo, CartItemRepo itemRepo,
                       ProductVariantRepo variantRepo, UserRepo userRepo) {
        this.cartRepo = cartRepo;
        this.itemRepo = itemRepo;
        this.variantRepo = variantRepo;
        this.userRepo = userRepo;
    }

    @Transactional(readOnly = true)
    public CartResponse getCart(String email) {
        return toResponse(currentUser(email));
    }

    /** Them mon; neu bien the da co trong gio thi cong don. */
    public CartResponse addItem(String email, Long variantId, Integer quantity) {
        if (variantId == null) {
            throw new InvalidCartRequestException("variantId is required");
        }
        int added = requirePositive(quantity);
        User user = currentUser(email);

        CartProductView product = productOf(variantId);
        requireOnSale(product);

        Cart cart = cartRepo.findByUser_Id(user.getId()).orElseGet(() -> createCart(user));
        CartItem item = itemRepo.findByCart_IdAndProductVariant_Id(cart.getId(), variantId)
            .orElseGet(() -> newItem(cart, variantId));

        // long de hai so int lon cong lai khong bi tran thanh so am
        long total = (long) item.getQuantity() + added;
        if (total > product.getStock()) {
            throw new InsufficientStockException(variantId, (int) Math.min(total, Integer.MAX_VALUE));
        }
        item.setQuantity((int) total);
        itemRepo.save(item);

        return toResponse(user);
    }

    /** Giam luon duoc phep; tang thi phai con ban va du ton. */
    public CartResponse updateItem(String email, long itemId, Integer quantity) {
        int requested = requirePositive(quantity);
        User user = currentUser(email);
        CartItem item = ownItem(itemId, user);

        if (requested > item.getQuantity()) {
            CartProductView product = productOf(item.getProductVariant().getId());
            requireOnSale(product);
            if (requested > product.getStock()) {
                throw new InsufficientStockException(product.getVariantId(), requested);
            }
        }
        item.setQuantity(requested);

        return toResponse(user);
    }

    /** Xoa han dong, de them lai cung bien the khong vuong rang buoc UNIQUE. */
    public CartResponse removeItem(String email, long itemId) {
        User user = currentUser(email);
        itemRepo.delete(ownItem(itemId, user));
        itemRepo.flush();

        return toResponse(user);
    }

    private User currentUser(String email) {
        return userRepo.findByEmail(email)
            .orElseThrow(() -> new ResourceNotFoundException("User not found"));
    }

    /** Mon cua nguoi khac cung tra 404, khong tiet lo la no ton tai. */
    private CartItem ownItem(long itemId, User user) {
        return itemRepo.findByIdAndCart_User_Id(itemId, user.getId())
            .orElseThrow(() -> new ResourceNotFoundException("Cart item " + itemId + " not found"));
    }

    private Cart createCart(User user) {
        Cart cart = new Cart();
        cart.setUser(user);
        return cartRepo.save(cart);
    }

    private CartProductView productOf(long variantId) {
        return itemRepo.findProductByVariantId(variantId)
            .orElseThrow(() -> new ResourceNotFoundException("Product variant " + variantId + " not found"));
    }

    private CartItem newItem(Cart cart, long variantId) {
        CartItem item = new CartItem();
        item.setCart(cart);
        // Chi can khoa ngoai, khong nap bien the
        item.setProductVariant(variantRepo.getReferenceById(variantId));
        return item;
    }

    private static int requirePositive(Integer quantity) {
        if (quantity == null || quantity <= 0) {
            throw new InvalidCartRequestException("quantity must be greater than zero");
        }
        return quantity;
    }

    private static void requireOnSale(CartProductView product) {
        if (product.getOnSale() == 0) {
            throw new ProductUnavailableException(product.getVariantId());
        }
    }

    private CartResponse toResponse(User user) {
        List<CartItemResponse> items = cartRepo.findByUser_Id(user.getId())
            .map(cart -> itemRepo.findLines(cart.getId()))
            .orElse(List.of())
            .stream()
            .map(CartService::toItemResponse)
            .toList();

        BigDecimal subtotal = items.stream()
            .filter(item -> item.status() == CartItemStatus.AVAILABLE)
            .map(CartItemResponse::lineTotal)
            .reduce(BigDecimal.ZERO, BigDecimal::add);

        return new CartResponse(items, subtotal);
    }

    private static CartItemResponse toItemResponse(CartLineView line) {
        int quantity = line.getQuantity();
        int stock = line.getStock();

        CartItemStatus status;
        if (line.getOnSale() == 0) {
            status = CartItemStatus.DISCONTINUED;
        } else if (stock == 0) {
            status = CartItemStatus.OUT_OF_STOCK;
        } else if (quantity > stock) {
            status = CartItemStatus.INSUFFICIENT_STOCK;
        } else {
            status = CartItemStatus.AVAILABLE;
        }
        int maxQuantity = status == CartItemStatus.DISCONTINUED ? 0 : stock;

        // Gia lay tu san pham luc xem; chi chot gia khi dat hang
        BigDecimal unitPrice = line.getUnitPrice();

        return new CartItemResponse(
            line.getItemId(), line.getVariantId(), line.getProductId(), line.getProductName(),
            line.getSize(), line.getColor(),
            unitPrice, quantity, unitPrice.multiply(BigDecimal.valueOf(quantity)),
            maxQuantity, quantity < maxQuantity, status);
    }
}
