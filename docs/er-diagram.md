# WELO Entity-Relationship Diagram (DL-2)

Generated from Flyway schema migrations (`V1__init_schema.sql` through `V7__voucher_code_not_unique.sql`).

The Mermaid source is the editable diagram. Its exported handoff image is [er-diagram.svg](er-diagram.svg).

![WELO ER diagram](er-diagram.svg)

```mermaid
erDiagram
    USERS ||--o| BODY_PROFILE : "1-1"
    USERS ||--o| CARTS : "1-1"
    USERS ||--o{ ORDERS : "places"
    USERS ||--o{ REFRESH_TOKENS : "holds"
    USERS ||--o{ OTP_CODES : "verifies"
    USERS ||--o{ USER_VOUCHERS : "claims"
    USERS ||--o{ VOUCHER_USAGES : "redeems"
    USERS ||--o{ OUTFIT_RECOMMENDATION : "receives"

    CATEGORIES ||--o{ CATEGORIES : "parent"
    CATEGORIES ||--o{ PRODUCTS : "contains"

    PRODUCTS ||--o{ PRODUCT_VARIANTS : "has"
    PRODUCTS ||--o{ PRODUCT_IMAGES : "has"
    PRODUCTS ||--o{ PRODUCT_TAGS : "tagged"
    TAGS ||--o{ PRODUCT_TAGS : "applied_to"

    PRODUCT_VARIANTS ||--o{ INVENTORY_ADJUSTMENTS : "adjusted_by"
    CARTS ||--o{ CART_ITEMS : "contains"
    PRODUCT_VARIANTS ||--o{ CART_ITEMS : "added_to"

    ORDERS ||--o{ ORDER_ITEMS : "includes"
    ORDERS ||--o{ ORDER_STATUS_HISTORY : "tracks"
    ORDERS ||--o{ VOUCHER_USAGES : "applies"
    PRODUCT_VARIANTS ||--o{ ORDER_ITEMS : "purchased_in"
    VOUCHERS ||--o{ USER_VOUCHERS : "claimed_as"
    VOUCHERS ||--o{ VOUCHER_USAGES : "used_in"
    ORDER_ITEMS ||--o{ RETURN_REQUESTS : "requested_for"
```

## Notes
- **Migrations covered (`V1`–`V7`):**
  - `V1`: Core schema (`users`, `body_profile`, `categories`, `tags`, `products`, `product_variants`, `product_tags`, `carts`, `cart_items`, `orders`, `order_items`, `order_status_history`, `vouchers`, `voucher_usages`, `refresh_tokens`, `otp_codes`, `outfit_recommendation`, `return_requests`).
  - `V2`: Adds `STAFF` role to `users.role` and replaces `products.image_url` with `product_images`.
  - `V3`: Hardens `otp_codes` (`attempts`, `VARCHAR(64)`) and adds expiry indexes.
  - `V4`: Adds `vouchers.claimed_count` and `user_vouchers` (customer voucher wallet).
  - `V5`: Adds `orders.recipient_name`, `recipient_phone`, `note`, and `RETURNING` status on `orders` / `order_status_history`.
  - `V6`: Adds `inventory_adjustments` audit history for manual stock changes.
  - `V7`: Drops the `UNIQUE` index on `vouchers.code` so vouchers are identified by `id` and campaign codes can be reused across campaigns; strips legacy `__deleted_<id>` suffixes.
- **Schema Compliance (`TR-C1`):** 21 tables across migrations V1–V7, including the junction tables `product_tags`, `cart_items`, and `order_items`; this exceeds the minimum entity, junction-table, and column requirements.
- **3NF & Intentional Denormalization (`FR-4.5`):** `order_items.unit_price`, `orders.shipping_address_text`, `orders.recipient_name`, and `orders.recipient_phone` snapshot checkout values at order placement time so historical orders remain immutable when catalog prices or user profiles change.
- **Soft delete & Auditing:** Core entities include `created_at`, `created_by`, `updated_at`, `updated_by`, `deleted_at`, `deleted_by`.
