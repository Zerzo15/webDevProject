# WELO Entity-Relationship Diagram (DL-2)

Generated from Flyway schema migrations (`V1__init_schema.sql`, `V2__add_product_image_and_staff_role.sql`, `V3__increase_otp_size.sql`).

```mermaid
erDiagram
    USERS ||--o| BODY_PROFILE : "1-1"
    USERS ||--o| CARTS : "1-1"
    USERS ||--o{ ORDERS : "places"
    USERS ||--o{ REFRESH_TOKENS : "holds"
    USERS ||--o{ OTP_CODES : "verifies"
    USERS ||--o{ VOUCHER_USAGES : "redeems"
    USERS ||--o{ OUTFIT_RECOMMENDATION : "receives"

    CATEGORIES ||--o{ CATEGORIES : "parent"
    CATEGORIES ||--o{ PRODUCTS : "contains"

    PRODUCTS ||--o{ PRODUCT_VARIANTS : "has"
    PRODUCTS ||--o{ PRODUCT_IMAGES : "has"
    PRODUCTS ||--o{ PRODUCT_TAGS : "tagged"
    TAGS ||--o{ PRODUCT_TAGS : "applied_to"

    CARTS ||--o{ CART_ITEMS : "contains"
    PRODUCT_VARIANTS ||--o{ CART_ITEMS : "added_to"

    ORDERS ||--o{ ORDER_ITEMS : "includes"
    ORDERS ||--o{ ORDER_STATUS_HISTORY : "tracks"
    ORDERS ||--o{ VOUCHER_USAGES : "applies"
    PRODUCT_VARIANTS ||--o{ ORDER_ITEMS : "purchased_in"
    VOUCHERS ||--o{ VOUCHER_USAGES : "used_in"
    ORDER_ITEMS ||--o{ RETURN_REQUESTS : "requested_for"
```

## Notes
- **Junction tables (Many-to-Many):** `product_tags` (`products` ⇄ `tags`), `cart_items` (`carts` ⇄ `product_variants`), `order_items` (`orders` ⇄ `product_variants`).
- **3NF intentional denormalization:** `order_items.unit_price` and `orders.shipping_address_text` snapshot checkout values at order placement time so historical orders remain immutable when catalog prices or user profiles change.
- **Soft delete & Auditing:** Core entities include `created_at`, `created_by`, `updated_at`, `updated_by`, `deleted_at`, `deleted_by`.
