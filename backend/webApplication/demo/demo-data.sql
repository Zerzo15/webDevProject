-- demo-data.sql: du lieu mau de demo "Don cua toi", quan tri don va ton kho.
--
-- KHONG phai migration Flyway (nam ngoai db/migrations), chi chay tay tren DB dev.
-- Chay lai duoc nhieu lan: moi lan xoa du lieu demo cu (slug/ma/khoa bat dau bang "demo") roi tao lai.
--
-- Dieu kien: da chay backend it nhat mot lan de Flyway tao bang, va tai khoan demo da co
-- (chay backend voi profile "demo" va app.demo.enabled=true). Cac don mau thuoc ve
-- customer@welo.vn; neu tai khoan nay chua co, script dung lai voi loi "user_id cannot be null".
-- Script khong tao mat khau; mat khau tai khoan la gia tri app.demo.seed-password ban da cau hinh.
--
-- Chay (PowerShell, thay ten DB neu khac):
--   & "C:\Program Files\MySQL\MySQL Server 8.0\bin\mysql.exe" -u root -p --default-character-set=utf8mb4 welo_db -e "source D:/webDevProject/backend/webApplication/demo/demo-data.sql"
--
-- Gio dung NOW() theo mui gio cua may chu MySQL; backend co the hien lech vai gio, khong anh huong demo.

SET NAMES utf8mb4;
SET @cust  := (SELECT id FROM users WHERE email = 'customer@welo.vn' AND deleted_at IS NULL);
SET @staff := 'staff@welo.vn';
SET @cemail := 'customer@welo.vn';

-- ---------------------------------------------------------------- 0. Don du lieu demo cu
-- Don truoc (xoa kem dong hang, lich su, luot dung voucher), roi voucher, san pham, danh muc.
DELETE FROM orders     WHERE idempotency_key LIKE 'demo-%';
DELETE FROM vouchers   WHERE code LIKE 'DEMO%';
DELETE FROM products   WHERE slug LIKE 'demo-%';
DELETE FROM categories WHERE slug LIKE 'demo-%';

-- ---------------------------------------------------------------- 1. Danh muc, san pham, bien the
INSERT INTO categories (name, slug, description, display_order, is_active, created_at, created_by) VALUES
  ('Áo',        'demo-ao',        'Áo thun, áo khoác', 1, b'1', NOW(6), 'demo'),
  ('Quần',      'demo-quan',      'Quần jean, quần short', 2, b'1', NOW(6), 'demo'),
  ('Phụ kiện',  'demo-phu-kien',  'Mũ, tất', 3, b'1', NOW(6), 'demo');

SET @c_ao  := (SELECT id FROM categories WHERE slug = 'demo-ao');
SET @c_quan := (SELECT id FROM categories WHERE slug = 'demo-quan');
SET @c_pk  := (SELECT id FROM categories WHERE slug = 'demo-phu-kien');

INSERT INTO products (name, slug, description, brand, material, base_price, weight_grams, is_active, category_id, created_at, created_by) VALUES
  ('Áo thun Airism',        'demo-ao-thun-airism',  'Áo thun thoáng mát', 'WELO', 'Cotton',   199000, 200, b'1', @c_ao,   NOW(6), 'demo'),
  ('Áo khoác chống nắng',   'demo-ao-khoac',        'Áo khoác nhẹ chống UV', 'WELO', 'Polyester', 399000, 350, b'1', @c_ao,   NOW(6), 'demo'),
  ('Quần jean slim',        'demo-quan-jean',       'Quần jean ôm vừa', 'WELO', 'Denim',    499000, 600, b'1', @c_quan, NOW(6), 'demo'),
  ('Quần short kaki',       'demo-quan-short',      'Quần short kaki', 'WELO', 'Cotton',   299000, 350, b'1', @c_quan, NOW(6), 'demo'),
  ('Mũ lưỡi trai',          'demo-mu',              'Mũ lưỡi trai', 'WELO', 'Cotton',   149000, 120, b'1', @c_pk,   NOW(6), 'demo'),
  ('Tất cổ cao',            'demo-tat',             'Tất cổ cao', 'WELO', 'Cotton',    59000,  60, b'1', @c_pk,   NOW(6), 'demo');

SET @p_ao    := (SELECT id FROM products WHERE slug = 'demo-ao-thun-airism');
SET @p_khoac := (SELECT id FROM products WHERE slug = 'demo-ao-khoac');
SET @p_jean  := (SELECT id FROM products WHERE slug = 'demo-quan-jean');
SET @p_short := (SELECT id FROM products WHERE slug = 'demo-quan-short');
SET @p_mu    := (SELECT id FROM products WHERE slug = 'demo-mu');
SET @p_tat   := (SELECT id FROM products WHERE slug = 'demo-tat');

-- Ton kho co ca so lon (de demo dat hang) va so nho (de demo canh bao, dieu chinh ton)
INSERT INTO product_variants (product_id, color, size, stock_quantity, version) VALUES
  (@p_ao,    'Đen',   'M',  40, 0),
  (@p_ao,    'Trắng', 'L',  25, 0),
  (@p_ao,    'Đen',   'XL',  3, 0),
  (@p_khoac, 'Xám',   'L',  12, 0),
  (@p_khoac, 'Xám',   'XL',  0, 0),
  (@p_jean,  'Xanh',  '30', 18, 0),
  (@p_jean,  'Xanh',  '32',  6, 0),
  (@p_short, 'Be',    '32', 20, 0),
  (@p_mu,    'Đen',   'Free', 50, 0),
  (@p_tat,   'Trắng', 'Free', 100, 0);

SET @v_ao_den_m   := (SELECT id FROM product_variants WHERE product_id = @p_ao    AND color = 'Đen'   AND size = 'M');
SET @v_ao_trang_l := (SELECT id FROM product_variants WHERE product_id = @p_ao    AND color = 'Trắng' AND size = 'L');
SET @v_khoac_l    := (SELECT id FROM product_variants WHERE product_id = @p_khoac AND size = 'L');
SET @v_jean_30    := (SELECT id FROM product_variants WHERE product_id = @p_jean  AND size = '30');
SET @v_short_32   := (SELECT id FROM product_variants WHERE product_id = @p_short AND size = '32');
SET @v_mu         := (SELECT id FROM product_variants WHERE product_id = @p_mu);
SET @v_tat        := (SELECT id FROM product_variants WHERE product_id = @p_tat);

-- ---------------------------------------------------------------- 2. Voucher va vi voucher cua khach
INSERT INTO vouchers (code, type, discount_value, max_discount_amount, min_order_amount,
                      start_date, end_date, is_active, usage_limit, used_count, claimed_count, created_at, created_by) VALUES
  ('DEMO10',     'PERCENT',      10,    50000, 200000, NOW(6) - INTERVAL 30 DAY, NOW(6) + INTERVAL 90 DAY, b'1', 100, 1, 1, NOW(6), 'demo'),
  ('DEMO50K',    'FIXED_AMOUNT', 50000, NULL,  300000, NOW(6) - INTERVAL 30 DAY, NOW(6) + INTERVAL 90 DAY, b'1', 100, 0, 1, NOW(6), 'demo'),
  ('DEMOSHIP',   'FREESHIP',     30000, NULL,  0,      NOW(6) - INTERVAL 30 DAY, NOW(6) + INTERVAL 90 DAY, b'1', 100, 0, 0, NOW(6), 'demo');

SET @vc10  := (SELECT id FROM vouchers WHERE code = 'DEMO10');
SET @vc50  := (SELECT id FROM vouchers WHERE code = 'DEMO50K');

-- Phieu DEMO10 da dung cho don #1 (used_at); phieu DEMO50K con nguyen trong vi
INSERT INTO user_vouchers (user_id, voucher_id, claimed_at, used_at) VALUES
  (@cust, @vc10, NOW(6) - INTERVAL 5 DAY, NOW(6) - INTERVAL 2 DAY),
  (@cust, @vc50, NOW(6) - INTERVAL 4 DAY, NULL);

-- ---------------------------------------------------------------- 3. Don hang (thanh toan COD)
-- tong = tam tinh + phi van chuyen - giam gia - giam phi van chuyen
-- Cot idempotency_key bat dau bang "demo-" de lan chay sau xoa duoc.

-- D1 Cho xac nhan, co voucher DEMO10 (de thu canh bao mat voucher khi khach huy)
--    tam tinh 897.000 (2 ao + 1 quan jean), giam 50.000 (10% bi chan o 50.000), phi 0
INSERT INTO orders (user_id, status, total_amount, discount_amount, shipping_fee, shipping_discount, payment_method,
                    shipping_address_text, recipient_name, recipient_phone, note, voucher_id, idempotency_key, created_at, created_by)
VALUES (@cust, 'PENDING_CONFIRMATION', 847000, 50000, 0, 0, 'COD',
        '12 Lê Lợi, Quận 1, TP.HCM', 'Nguyễn An', '0901234567', 'Giao giờ hành chính', @vc10, 'demo-order-1',
        NOW(6) - INTERVAL 2 DAY, @cemail);
SET @o1 := LAST_INSERT_ID();
INSERT INTO order_items (order_id, product_variant_id, quantity, unit_price) VALUES
  (@o1, @v_ao_den_m, 2, 199000), (@o1, @v_jean_30, 1, 499000);
INSERT INTO order_status_history (order_id, from_status, to_status, changed_by, changed_at, reason) VALUES
  (@o1, NULL, 'PENDING_CONFIRMATION', @cemail, NOW(6) - INTERVAL 2 DAY, NULL);
INSERT INTO voucher_usages (voucher_id, user_id, order_id, used_at) VALUES (@vc10, @cust, @o1, NOW(6) - INTERVAL 2 DAY);

-- D2 Cho xac nhan, khong voucher. Tam tinh 267.000 + phi 30.000
INSERT INTO orders (user_id, status, total_amount, discount_amount, shipping_fee, shipping_discount, payment_method,
                    shipping_address_text, recipient_name, recipient_phone, idempotency_key, created_at, created_by)
VALUES (@cust, 'PENDING_CONFIRMATION', 297000, 0, 30000, 0, 'COD',
        '12 Lê Lợi, Quận 1, TP.HCM', 'Nguyễn An', '0901234567', 'demo-order-2', NOW(6) - INTERVAL 1 DAY, @cemail);
SET @o2 := LAST_INSERT_ID();
INSERT INTO order_items (order_id, product_variant_id, quantity, unit_price) VALUES
  (@o2, @v_mu, 1, 149000), (@o2, @v_tat, 2, 59000);
INSERT INTO order_status_history (order_id, from_status, to_status, changed_by, changed_at) VALUES
  (@o2, NULL, 'PENDING_CONFIRMATION', @cemail, NOW(6) - INTERVAL 1 DAY);

-- D3 Cho lay hang. Tam tinh 399.000 + phi 30.000
INSERT INTO orders (user_id, status, total_amount, discount_amount, shipping_fee, shipping_discount, payment_method,
                    shipping_address_text, recipient_name, recipient_phone, idempotency_key, created_at, created_by)
VALUES (@cust, 'AWAITING_PICKUP', 429000, 0, 30000, 0, 'COD',
        '45 Nguyễn Huệ, Quận 1, TP.HCM', 'Trần Bình', '0912345678', 'demo-order-3', NOW(6) - INTERVAL 3 DAY, @cemail);
SET @o3 := LAST_INSERT_ID();
INSERT INTO order_items (order_id, product_variant_id, quantity, unit_price) VALUES (@o3, @v_khoac_l, 1, 399000);
INSERT INTO order_status_history (order_id, from_status, to_status, changed_by, changed_at) VALUES
  (@o3, NULL, 'PENDING_CONFIRMATION', @cemail, NOW(6) - INTERVAL 3 DAY),
  (@o3, 'PENDING_CONFIRMATION', 'AWAITING_PICKUP', @staff, NOW(6) - INTERVAL 3 DAY + INTERVAL 1 HOUR);

-- D4 Dang giao. Tam tinh 498.000 + phi 30.000
INSERT INTO orders (user_id, status, total_amount, discount_amount, shipping_fee, shipping_discount, payment_method, tracking_code,
                    shipping_address_text, recipient_name, recipient_phone, idempotency_key, created_at, created_by)
VALUES (@cust, 'SHIPPING', 528000, 0, 30000, 0, 'COD', 'GHN123456',
        '12 Lê Lợi, Quận 1, TP.HCM', 'Nguyễn An', '0901234567', 'demo-order-4', NOW(6) - INTERVAL 4 DAY, @cemail);
SET @o4 := LAST_INSERT_ID();
INSERT INTO order_items (order_id, product_variant_id, quantity, unit_price) VALUES
  (@o4, @v_short_32, 1, 299000), (@o4, @v_ao_trang_l, 1, 199000);
INSERT INTO order_status_history (order_id, from_status, to_status, changed_by, changed_at) VALUES
  (@o4, NULL, 'PENDING_CONFIRMATION', @cemail, NOW(6) - INTERVAL 4 DAY),
  (@o4, 'PENDING_CONFIRMATION', 'AWAITING_PICKUP', @staff, NOW(6) - INTERVAL 4 DAY + INTERVAL 1 HOUR),
  (@o4, 'AWAITING_PICKUP', 'SHIPPING', @staff, NOW(6) - INTERVAL 3 DAY);

-- D5 Da giao (khach bam "Da nhan hang"). Tam tinh 499.000 + phi 30.000
INSERT INTO orders (user_id, status, total_amount, discount_amount, shipping_fee, shipping_discount, payment_method, tracking_code,
                    shipping_address_text, recipient_name, recipient_phone, idempotency_key, created_at, created_by)
VALUES (@cust, 'DELIVERED', 529000, 0, 30000, 0, 'COD', 'GHN654321',
        '12 Lê Lợi, Quận 1, TP.HCM', 'Nguyễn An', '0901234567', 'demo-order-5', NOW(6) - INTERVAL 6 DAY, @cemail);
SET @o5 := LAST_INSERT_ID();
INSERT INTO order_items (order_id, product_variant_id, quantity, unit_price) VALUES (@o5, @v_jean_30, 1, 499000);
INSERT INTO order_status_history (order_id, from_status, to_status, changed_by, changed_at) VALUES
  (@o5, NULL, 'PENDING_CONFIRMATION', @cemail, NOW(6) - INTERVAL 6 DAY),
  (@o5, 'PENDING_CONFIRMATION', 'AWAITING_PICKUP', @staff, NOW(6) - INTERVAL 6 DAY + INTERVAL 1 HOUR),
  (@o5, 'AWAITING_PICKUP', 'SHIPPING', @staff, NOW(6) - INTERVAL 5 DAY),
  (@o5, 'SHIPPING', 'DELIVERED', @staff, NOW(6) - INTERVAL 1 DAY);

-- D6 Hoan tat. Tam tinh 398.000 + phi 30.000
INSERT INTO orders (user_id, status, total_amount, discount_amount, shipping_fee, shipping_discount, payment_method, tracking_code,
                    shipping_address_text, recipient_name, recipient_phone, idempotency_key, created_at, created_by)
VALUES (@cust, 'COMPLETED', 428000, 0, 30000, 0, 'COD', 'GHN111222',
        '12 Lê Lợi, Quận 1, TP.HCM', 'Nguyễn An', '0901234567', 'demo-order-6', NOW(6) - INTERVAL 12 DAY, @cemail);
SET @o6 := LAST_INSERT_ID();
INSERT INTO order_items (order_id, product_variant_id, quantity, unit_price) VALUES
  (@o6, @v_ao_den_m, 1, 199000), (@o6, @v_ao_trang_l, 1, 199000);
INSERT INTO order_status_history (order_id, from_status, to_status, changed_by, changed_at) VALUES
  (@o6, NULL, 'PENDING_CONFIRMATION', @cemail, NOW(6) - INTERVAL 12 DAY),
  (@o6, 'PENDING_CONFIRMATION', 'AWAITING_PICKUP', @staff, NOW(6) - INTERVAL 12 DAY + INTERVAL 1 HOUR),
  (@o6, 'AWAITING_PICKUP', 'SHIPPING', @staff, NOW(6) - INTERVAL 11 DAY),
  (@o6, 'SHIPPING', 'DELIVERED', @staff, NOW(6) - INTERVAL 9 DAY),
  (@o6, 'DELIVERED', 'COMPLETED', @cemail, NOW(6) - INTERVAL 8 DAY);

-- D7 Khach tu huy. Tam tinh 59.000 + phi 30.000
INSERT INTO orders (user_id, status, total_amount, discount_amount, shipping_fee, shipping_discount, payment_method,
                    shipping_address_text, recipient_name, recipient_phone, idempotency_key, created_at, created_by)
VALUES (@cust, 'CANCELLED', 89000, 0, 30000, 0, 'COD',
        '12 Lê Lợi, Quận 1, TP.HCM', 'Nguyễn An', '0901234567', 'demo-order-7', NOW(6) - INTERVAL 7 DAY, @cemail);
SET @o7 := LAST_INSERT_ID();
INSERT INTO order_items (order_id, product_variant_id, quantity, unit_price) VALUES (@o7, @v_tat, 1, 59000);
INSERT INTO order_status_history (order_id, from_status, to_status, changed_by, changed_at, reason) VALUES
  (@o7, NULL, 'PENDING_CONFIRMATION', @cemail, NOW(6) - INTERVAL 7 DAY, NULL),
  (@o7, 'PENDING_CONFIRMATION', 'CANCELLED', @cemail, NOW(6) - INTERVAL 7 DAY + INTERVAL 2 HOUR, 'CHANGED_MIND');

-- D8 Dang hoan hang: shop bao giao that bai, chua nhan lai hang (de thu "Da nhan hang hoan"). Tam tinh 399.000 + phi 30.000
INSERT INTO orders (user_id, status, total_amount, discount_amount, shipping_fee, shipping_discount, payment_method, tracking_code,
                    shipping_address_text, recipient_name, recipient_phone, idempotency_key, created_at, created_by)
VALUES (@cust, 'RETURNING', 429000, 0, 30000, 0, 'COD', 'GHN333444',
        '88 Hai Bà Trưng, Quận 3, TP.HCM', 'Lê Cường', '0923456789', 'demo-order-8', NOW(6) - INTERVAL 8 DAY, @cemail);
SET @o8 := LAST_INSERT_ID();
INSERT INTO order_items (order_id, product_variant_id, quantity, unit_price) VALUES (@o8, @v_khoac_l, 1, 399000);
INSERT INTO order_status_history (order_id, from_status, to_status, changed_by, changed_at, reason) VALUES
  (@o8, NULL, 'PENDING_CONFIRMATION', @cemail, NOW(6) - INTERVAL 8 DAY, NULL),
  (@o8, 'PENDING_CONFIRMATION', 'AWAITING_PICKUP', @staff, NOW(6) - INTERVAL 8 DAY + INTERVAL 1 HOUR, NULL),
  (@o8, 'AWAITING_PICKUP', 'SHIPPING', @staff, NOW(6) - INTERVAL 7 DAY, NULL),
  (@o8, 'SHIPPING', 'RETURNING', @staff, NOW(6) - INTERVAL 5 DAY, 'DELIVERY_REFUSED: Khách không nhận hàng');

-- D9 Shop huy vi het hang. Tam tinh 299.000 + phi 30.000
INSERT INTO orders (user_id, status, total_amount, discount_amount, shipping_fee, shipping_discount, payment_method,
                    shipping_address_text, recipient_name, recipient_phone, idempotency_key, created_at, created_by)
VALUES (@cust, 'CANCELLED', 329000, 0, 30000, 0, 'COD',
        '12 Lê Lợi, Quận 1, TP.HCM', 'Nguyễn An', '0901234567', 'demo-order-9', NOW(6) - INTERVAL 10 DAY, @cemail);
SET @o9 := LAST_INSERT_ID();
INSERT INTO order_items (order_id, product_variant_id, quantity, unit_price) VALUES (@o9, @v_short_32, 1, 299000);
INSERT INTO order_status_history (order_id, from_status, to_status, changed_by, changed_at, reason) VALUES
  (@o9, NULL, 'PENDING_CONFIRMATION', @cemail, NOW(6) - INTERVAL 10 DAY, NULL),
  (@o9, 'PENDING_CONFIRMATION', 'CANCELLED', @staff, NOW(6) - INTERVAL 10 DAY + INTERVAL 3 HOUR, 'OUT_OF_STOCK');

-- ---------------------------------------------------------------- 4. Kiem tra nhanh
SELECT status, COUNT(*) AS so_don FROM orders WHERE idempotency_key LIKE 'demo-%' GROUP BY status;
SELECT p.name, v.color, v.size, v.stock_quantity FROM product_variants v JOIN products p ON p.id = v.product_id
 WHERE p.slug LIKE 'demo-%' ORDER BY p.id, v.id;
