-- demo-data.sql: du lieu mau de demo cua hang, gio hang, voucher, "Don cua toi", quan tri don va ton kho.
--
-- KHONG phai migration Flyway (nam ngoai db/migrations). Tu dong chay mot lan khi khoi dong
-- voi profile "demo" + app.demo.enabled=true (qua DemoDataSeeder), hoac chay tay tren DB dev.
-- Chay lai duoc nhieu lan: moi lan xoa du lieu demo cu (slug/ma/khoa bat dau bang "demo") roi tao lai.
--
-- Dieu kien: da chay backend it nhat mot lan de Flyway tao bang, va tai khoan demo da co
-- (chay backend voi profile "demo" va app.demo.enabled=true). Cac don mau thuoc ve
-- customer@welo.vn; neu tai khoan nay chua co, script dung lai voi loi "user_id cannot be null".
-- Script khong tao mat khau; mat khau tai khoan la gia tri app.demo.seed-password ban da cau hinh.
--
-- Chay tay (PowerShell, thay ten DB neu khac):
--   & "C:\Program Files\MySQL\MySQL Server 8.0\bin\mysql.exe" -u root -p --default-character-set=utf8mb4 welo_db -e "source D:/webDevProject/backend/webApplication/demo/demo-data.sql"

SET NAMES utf8mb4;
SET @cust  := (SELECT id FROM users WHERE email = 'customer@welo.vn' AND deleted_at IS NULL);
SET @staff := 'staff@welo.vn';
SET @admin := 'admin@welo.vn';
SET @cemail := 'customer@welo.vn';

-- ---------------------------------------------------------------- 0. Don du lieu demo cu
-- Don truoc (xoa kem dong hang, lich su, luot dung voucher), roi voucher, san pham, the, danh muc.
DELETE FROM orders     WHERE idempotency_key LIKE 'demo-%';
DELETE FROM vouchers   WHERE code LIKE 'DEMO%';
DELETE FROM products   WHERE slug LIKE 'demo-%';
DELETE FROM tags       WHERE slug LIKE 'demo-%';
DELETE FROM categories WHERE slug LIKE 'demo-%';

-- ---------------------------------------------------------------- 1. Danh muc (3 danh muc goc + 5 danh muc con)
INSERT INTO categories (name, slug, description, display_order, is_active, created_at, created_by) VALUES
  ('Áo',        'demo-ao',        'Áo thun, áo sơ mi, áo polo, áo khoác', 1, b'1', NOW(6), 'demo'),
  ('Quần',      'demo-quan',      'Quần jean, quần short, quần âu',       2, b'1', NOW(6), 'demo'),
  ('Phụ kiện',  'demo-phu-kien',  'Mũ, tất, túi xách, thắt lưng',         3, b'1', NOW(6), 'demo');

SET @c_ao   := (SELECT id FROM categories WHERE slug = 'demo-ao');
SET @c_quan := (SELECT id FROM categories WHERE slug = 'demo-quan');
SET @c_pk   := (SELECT id FROM categories WHERE slug = 'demo-phu-kien');

INSERT INTO categories (name, slug, description, parent_id, display_order, is_active, created_at, created_by) VALUES
  ('Áo thun & Polo', 'demo-ao-thun-polo', 'Áo thun cotton, áo polo mặc hằng ngày',  @c_ao,   4, b'1', NOW(6), 'demo'),
  ('Áo sơ mi',       'demo-ao-so-mi',     'Áo sơ mi công sở và casual',             @c_ao,   5, b'1', NOW(6), 'demo'),
  ('Quần Jeans',     'demo-quan-jeans',   'Quần denim co giãn nhiều phom dáng',     @c_quan, 6, b'1', NOW(6), 'demo'),
  ('Quần Tây & Kaki','demo-quan-au-kaki', 'Quần âu, quần kaki đi làm và dạo phố',   @c_quan, 7, b'1', NOW(6), 'demo'),
  ('Váy & Đầm',      'demo-vay-dam',      'Chân váy và đầm nữ thanh lịch',          NULL,    8, b'1', NOW(6), 'demo');

SET @c_ao_thun := (SELECT id FROM categories WHERE slug = 'demo-ao-thun-polo');
SET @c_so_mi   := (SELECT id FROM categories WHERE slug = 'demo-ao-so-mi');
SET @c_jeans   := (SELECT id FROM categories WHERE slug = 'demo-quan-jeans');
SET @c_kaki    := (SELECT id FROM categories WHERE slug = 'demo-quan-au-kaki');
SET @c_vay     := (SELECT id FROM categories WHERE slug = 'demo-vay-dam');

-- ---------------------------------------------------------------- 2. The san pham (10 tags)
INSERT INTO tags (name, slug, created_at, created_by) VALUES
  ('Unisex',      'demo-unisex',      NOW(6), 'demo'),
  ('Cotton 100%', 'demo-cotton-100',  NOW(6), 'demo'),
  ('Mùa hè',      'demo-mua-he',      NOW(6), 'demo'),
  ('Công sở',     'demo-cong-so',     NOW(6), 'demo'),
  ('Basic',       'demo-basic',       NOW(6), 'demo'),
  ('Streetwear',  'demo-streetwear',  NOW(6), 'demo'),
  ('Chống UV',    'demo-chong-uv',    NOW(6), 'demo'),
  ('Slim Fit',    'demo-slim-fit',    NOW(6), 'demo'),
  ('Oversize',    'demo-oversize',    NOW(6), 'demo'),
  ('Thể thao',    'demo-the-thao',    NOW(6), 'demo');

SET @t_unisex  := (SELECT id FROM tags WHERE slug = 'demo-unisex');
SET @t_cotton  := (SELECT id FROM tags WHERE slug = 'demo-cotton-100');
SET @t_he      := (SELECT id FROM tags WHERE slug = 'demo-mua-he');
SET @t_congso  := (SELECT id FROM tags WHERE slug = 'demo-cong-so');
SET @t_basic   := (SELECT id FROM tags WHERE slug = 'demo-basic');
SET @t_street  := (SELECT id FROM tags WHERE slug = 'demo-streetwear');
SET @t_uv      := (SELECT id FROM tags WHERE slug = 'demo-chong-uv');
SET @t_slim    := (SELECT id FROM tags WHERE slug = 'demo-slim-fit');
SET @t_over    := (SELECT id FROM tags WHERE slug = 'demo-oversize');
SET @t_sport   := (SELECT id FROM tags WHERE slug = 'demo-the-thao');

-- ---------------------------------------------------------------- 3. San pham (25 san pham thoi trang)
INSERT INTO products (name, slug, description, brand, material, base_price, weight_grams, is_active, category_id, created_at, created_by) VALUES
  ('Áo thun Airism',              'demo-ao-thun-airism',      'Áo thun thoáng mát co giãn nhẹ, thấm hút mồ hôi',        'WELO',        'Cotton',     199000, 200, b'1', @c_ao,      NOW(6), 'demo'),
  ('Áo khoác chống nắng',         'demo-ao-khoac',            'Áo khoác nhẹ chống tia UV UPF50+, phù hợp đi nắng',      'WELO',        'Polyester',  399000, 350, b'1', @c_ao,      NOW(6), 'demo'),
  ('Quần jean slim',              'demo-quan-jean',           'Quần jean ôm vừa, wash nhẹ tôn dáng',                     'WELO',        'Denim',      499000, 600, b'1', @c_quan,    NOW(6), 'demo'),
  ('Quần short kaki',             'demo-quan-short',          'Quần short kaki co giãn thoải mái dạo phố',               'WELO',        'Cotton',     299000, 350, b'1', @c_quan,    NOW(6), 'demo'),
  ('Mũ lưỡi trai',                'demo-mu',                  'Mũ lưỡi trai cotton form cứng điều chỉnh size',           'WELO',        'Cotton',     149000, 120, b'1', @c_pk,      NOW(6), 'demo'),
  ('Tất cổ cao',                  'demo-tat',                 'Tất cổ cao dệt gân thoáng khí',                           'WELO',        'Cotton',      59000,  60, b'1', @c_pk,      NOW(6), 'demo'),
  ('Áo thun Oversize Boxy',       'demo-ao-thun-boxy',        'Áo thun cotton 250gsm form boxy rộng rãi',                'WELO Studio', 'Cotton',     249000, 260, b'1', @c_ao_thun, NOW(6), 'demo'),
  ('Áo polo Pique Classic',       'demo-ao-polo-pique',       'Áo polo vải cá sấu thoáng khí cổ dệt kim',                'WELO',        'Cotton Pique',329000, 250, b'1', @c_ao_thun, NOW(6), 'demo'),
  ('Áo thun thể thao Dry-Fit',    'demo-ao-thun-dryfit',      'Áo thun siêu nhẹ khô nhanh dành cho vận động',            'WELO Sport',  'Polyester',  219000, 180, b'1', @c_ao_thun, NOW(6), 'demo'),
  ('Áo sơ mi Oxford dài tay',     'demo-ao-so-mi-oxford',     'Áo sơ mi Oxford đứng form, ít nhăn',                       'WELO',        'Cotton Oxford',449000, 310, b'1', @c_so_mi,   NOW(6), 'demo'),
  ('Áo sơ mi Linen cổ tàu',       'demo-ao-so-mi-linen',      'Áo sơ mi đũi linen thoáng mát cho mùa hè',                'WELO Studio', 'Linen',      419000, 270, b'1', @c_so_mi,   NOW(6), 'demo'),
  ('Áo sơ mi lụa công sở nữ',     'demo-ao-so-mi-lua-nu',     'Áo sơ mi nữ mềm mịn, sang trọng',                         'WELO',        'Lụa tổng hợp',389000, 220, b'1', @c_so_mi,   NOW(6), 'demo'),
  ('Áo hoodie nỉ bông Minimal',   'demo-ao-hoodie-minimal',   'Áo hoodie nỉ ngoại ấm áp có mũ hai lớp',                  'WELO Studio', 'Nỉ Cotton',  549000, 580, b'1', @c_ao,      NOW(6), 'demo'),
  ('Áo khoác bomber gió',         'demo-ao-khoac-bomber',     'Áo khoác bomber vải dù trượt nước nhẹ',                   'WELO Street', 'Nylon',      599000, 480, b'1', @c_ao,      NOW(6), 'demo'),
  ('Quần jean ống suông Straight','demo-quan-jean-straight',  'Quần jean ống đứng cổ điển màu xanh chàm',                'WELO',        'Denim',      529000, 650, b'1', @c_jeans,   NOW(6), 'demo'),
  ('Quần jean baggy Wash Xám',    'demo-quan-jean-baggy',     'Quần jean baggy trẻ trung phong cách streetwear',         'WELO Street', 'Denim',      549000, 660, b'1', @c_jeans,   NOW(6), 'demo'),
  ('Quần âu Slim Fit công sở',    'demo-quan-au-slim',        'Quần tây nam co giãn nhẹ, ly sắc nét',                   'WELO',        'Poly Rayon', 479000, 420, b'1', @c_kaki,    NOW(6), 'demo'),
  ('Quần kaki ống đứng Chino',    'demo-quan-kaki-chino',     'Quần kaki chino mềm mịn dễ phối đồ',                      'WELO',        'Cotton Twill',429000, 440, b'1', @c_kaki,    NOW(6), 'demo'),
  ('Quần jogger nỉ thể thao',     'demo-quan-jogger-ni',      'Quần jogger bo gấu năng động mặc ở nhà hoặc tập gym',     'WELO Sport',  'Cotton Nỉ',  349000, 410, b'1', @c_quan,    NOW(6), 'demo'),
  ('Chân váy xếp ly chữ A',       'demo-chan-vay-xep-ly',     'Chân váy ngắn chữ A kèm quần bảo hộ bên trong',           'WELO',        'Tuytsi',     329000, 290, b'1', @c_vay,     NOW(6), 'demo'),
  ('Đầm midi linen hai dây',      'demo-dam-midi-linen',      'Đầm suông dáng dài thoáng mát đi biển và dạo phố',        'WELO Studio', 'Linen',      569000, 340, b'1', @c_vay,     NOW(6), 'demo'),
  ('Đầm sơ mi thắt eo',           'demo-dam-so-mi',           'Đầm sơ mi thanh lịch kèm đai vải tôn vòng eo',            'WELO',        'Cotton Poplin',499000, 360, b'1', @c_vay,     NOW(6), 'demo'),
  ('Túi tote vải canvas WELO',    'demo-tui-tote-canvas',     'Túi tote canvas dày 14oz đựng vừa laptop 15 inch',        'WELO',        'Canvas',     189000, 280, b'1', @c_pk,      NOW(6), 'demo'),
  ('Thắt lưng da bò khóa kim',    'demo-that-lung-da',        'Thắt lưng da bò thật bản 3.5cm lịch lãm',                  'WELO',        'Da bò',      359000, 210, b'1', @c_pk,      NOW(6), 'demo'),
  ('Túi đeo chéo Utility',        'demo-tui-deo-cheo',        'Túi đeo chéo vải chống thấm nhiều ngăn tiện lợi',         'WELO Street', 'Polyester',  279000, 240, b'1', @c_pk,      NOW(6), 'demo');

SET @p_ao        := (SELECT id FROM products WHERE slug = 'demo-ao-thun-airism');
SET @p_khoac     := (SELECT id FROM products WHERE slug = 'demo-ao-khoac');
SET @p_jean      := (SELECT id FROM products WHERE slug = 'demo-quan-jean');
SET @p_short     := (SELECT id FROM products WHERE slug = 'demo-quan-short');
SET @p_mu        := (SELECT id FROM products WHERE slug = 'demo-mu');
SET @p_tat       := (SELECT id FROM products WHERE slug = 'demo-tat');
SET @p_boxy      := (SELECT id FROM products WHERE slug = 'demo-ao-thun-boxy');
SET @p_polo      := (SELECT id FROM products WHERE slug = 'demo-ao-polo-pique');
SET @p_dryfit    := (SELECT id FROM products WHERE slug = 'demo-ao-thun-dryfit');
SET @p_oxford    := (SELECT id FROM products WHERE slug = 'demo-ao-so-mi-oxford');
SET @p_linen     := (SELECT id FROM products WHERE slug = 'demo-ao-so-mi-linen');
SET @p_lua       := (SELECT id FROM products WHERE slug = 'demo-ao-so-mi-lua-nu');
SET @p_hoodie    := (SELECT id FROM products WHERE slug = 'demo-ao-hoodie-minimal');
SET @p_bomber    := (SELECT id FROM products WHERE slug = 'demo-ao-khoac-bomber');
SET @p_straight  := (SELECT id FROM products WHERE slug = 'demo-quan-jean-straight');
SET @p_baggy     := (SELECT id FROM products WHERE slug = 'demo-quan-jean-baggy');
SET @p_au        := (SELECT id FROM products WHERE slug = 'demo-quan-au-slim');
SET @p_chino     := (SELECT id FROM products WHERE slug = 'demo-quan-kaki-chino');
SET @p_jogger    := (SELECT id FROM products WHERE slug = 'demo-quan-jogger-ni');
SET @p_chanvay   := (SELECT id FROM products WHERE slug = 'demo-chan-vay-xep-ly');
SET @p_dammidi   := (SELECT id FROM products WHERE slug = 'demo-dam-midi-linen');
SET @p_damsomi   := (SELECT id FROM products WHERE slug = 'demo-dam-so-mi');
SET @p_tote      := (SELECT id FROM products WHERE slug = 'demo-tui-tote-canvas');
SET @p_belt      := (SELECT id FROM products WHERE slug = 'demo-that-lung-da');
SET @p_crossbody := (SELECT id FROM products WHERE slug = 'demo-tui-deo-cheo');

-- Gan the nhieu-nhieu (~38 dong product_tags)
INSERT INTO product_tags (product_id, tag_id) VALUES
  (@p_ao, @t_unisex), (@p_ao, @t_cotton), (@p_ao, @t_basic),
  (@p_khoac, @t_unisex), (@p_khoac, @t_uv), (@p_khoac, @t_he),
  (@p_jean, @t_slim), (@p_jean, @t_basic),
  (@p_short, @t_cotton), (@p_short, @t_he),
  (@p_mu, @t_unisex), (@p_mu, @t_street),
  (@p_tat, @t_unisex), (@p_tat, @t_sport),
  (@p_boxy, @t_unisex), (@p_boxy, @t_cotton), (@p_boxy, @t_over),
  (@p_polo, @t_cotton), (@p_polo, @t_congso), (@p_polo, @t_basic),
  (@p_dryfit, @t_sport), (@p_dryfit, @t_he),
  (@p_oxford, @t_congso), (@p_oxford, @t_cotton),
  (@p_linen, @t_he), (@p_linen, @t_basic),
  (@p_lua, @t_congso),
  (@p_hoodie, @t_unisex), (@p_hoodie, @t_over), (@p_hoodie, @t_street),
  (@p_bomber, @t_street), (@p_bomber, @t_unisex),
  (@p_straight, @t_basic),
  (@p_baggy, @t_street), (@p_baggy, @t_over),
  (@p_au, @t_congso), (@p_au, @t_slim),
  (@p_chino, @t_congso), (@p_chino, @t_cotton);

-- ---------------------------------------------------------------- 4. Bien the san pham (75 variants)
-- Ton kho co ca so lon (de demo dat hang) va so nho (de demo canh bao, dieu chinh ton)
INSERT INTO product_variants (product_id, color, size, stock_quantity, version) VALUES
  (@p_ao,        'Đen',      'M',    40, 0),
  (@p_ao,        'Trắng',    'L',    25, 0),
  (@p_ao,        'Đen',      'XL',    3, 0),
  (@p_khoac,     'Xám',      'L',    12, 0),
  (@p_khoac,     'Xám',      'XL',    0, 0),
  (@p_jean,      'Xanh',     '30',   18, 0),
  (@p_jean,      'Xanh',     '32',    6, 0),
  (@p_short,     'Be',       '32',   20, 0),
  (@p_mu,        'Đen',      'Free', 50, 0),
  (@p_tat,       'Trắng',    'Free',100, 0),
  -- Bien the bo sung cho 25 san pham
  (@p_ao,        'Trắng',    'S',    30, 0),
  (@p_ao,        'Xanh Navy','M',    22, 0),
  (@p_khoac,     'Xanh Navy','M',    15, 0),
  (@p_khoac,     'Be',       'S',    14, 0),
  (@p_jean,      'Đen',      '29',   16, 0),
  (@p_jean,      'Đen',      '31',   14, 0),
  (@p_short,     'Đen',      '30',   25, 0),
  (@p_short,     'Xanh Rêu', '31',   18, 0),
  (@p_mu,        'Be',       'Free', 35, 0),
  (@p_tat,       'Đen',      'Free', 80, 0),
  (@p_boxy,      'Đen',      'M',    28, 0),
  (@p_boxy,      'Đen',      'L',    24, 0),
  (@p_boxy,      'Trắng',    'M',    32, 0),
  (@p_boxy,      'Xám',      'XL',   15, 0),
  (@p_polo,      'Xanh Navy','M',    30, 0),
  (@p_polo,      'Xanh Navy','L',    22, 0),
  (@p_polo,      'Trắng',    'M',    26, 0),
  (@p_polo,      'Đen',      'L',    19, 0),
  (@p_dryfit,    'Đen',      'M',    34, 0),
  (@p_dryfit,    'Xám',      'L',    28, 0),
  (@p_dryfit,    'Xanh Navy','XL',   16, 0),
  (@p_oxford,    'Trắng',    'M',    20, 0),
  (@p_oxford,    'Trắng',    'L',    18, 0),
  (@p_oxford,    'Xanh Nhạt','M',    24, 0),
  (@p_oxford,    'Xanh Nhạt','L',    14, 0),
  (@p_linen,     'Be',       'M',    19, 0),
  (@p_linen,     'Trắng',    'L',    21, 0),
  (@p_linen,     'Nâu',      'M',    11, 0),
  (@p_lua,       'Trắng Kem','S',    22, 0),
  (@p_lua,       'Trắng Kem','M',    25, 0),
  (@p_lua,       'Đen',      'M',    17, 0),
  (@p_hoodie,    'Đen',      'L',    16, 0),
  (@p_hoodie,    'Xám Tiêu', 'M',    20, 0),
  (@p_hoodie,    'Xám Tiêu', 'XL',    8, 0),
  (@p_bomber,    'Đen',      'M',    12, 0),
  (@p_bomber,    'Xanh Rêu', 'L',    10, 0),
  (@p_bomber,    'Xanh Rêu', 'XL',    5, 0),
  (@p_straight,  'Xanh Chàm','29',   18, 0),
  (@p_straight,  'Xanh Chàm','30',   22, 0),
  (@p_straight,  'Xanh Chàm','32',   15, 0),
  (@p_baggy,     'Xám Wash', '29',   14, 0),
  (@p_baggy,     'Xám Wash', '30',   19, 0),
  (@p_baggy,     'Xám Wash', '31',   12, 0),
  (@p_au,        'Đen',      '29',   20, 0),
  (@p_au,        'Đen',      '30',   24, 0),
  (@p_au,        'Xám Đậm',  '31',   16, 0),
  (@p_chino,     'Be',       '30',   22, 0),
  (@p_chino,     'Nâu',      '31',   18, 0),
  (@p_chino,     'Xanh Navy','32',   14, 0),
  (@p_jogger,    'Đen',      'M',    26, 0),
  (@p_jogger,    'Xám',      'L',    21, 0),
  (@p_jogger,    'Đen',      'XL',   13, 0),
  (@p_chanvay,   'Đen',      'S',    24, 0),
  (@p_chanvay,   'Đen',      'M',    20, 0),
  (@p_chanvay,   'Be',       'S',    15, 0),
  (@p_dammidi,   'Be',       'S',    14, 0),
  (@p_dammidi,   'Trắng',    'M',    16, 0),
  (@p_damsomi,   'Xanh Nhạt','S',    18, 0),
  (@p_damsomi,   'Trắng',    'M',    15, 0),
  (@p_tote,      'Kem',      'Free', 45, 0),
  (@p_tote,      'Đen',      'Free', 38, 0),
  (@p_belt,      'Đen',      'Free', 25, 0),
  (@p_belt,      'Nâu',      'Free', 20, 0),
  (@p_crossbody, 'Đen',      'Free', 30, 0),
  (@p_crossbody, 'Xanh Rêu', 'Free', 18, 0);

SET @v_ao_den_m   := (SELECT id FROM product_variants WHERE product_id = @p_ao    AND color = 'Đen'   AND size = 'M');
SET @v_ao_trang_l := (SELECT id FROM product_variants WHERE product_id = @p_ao    AND color = 'Trắng' AND size = 'L');
SET @v_khoac_l    := (SELECT id FROM product_variants WHERE product_id = @p_khoac AND color = 'Xám'   AND size = 'L');
SET @v_jean_30    := (SELECT id FROM product_variants WHERE product_id = @p_jean  AND color = 'Xanh'  AND size = '30');
SET @v_short_32   := (SELECT id FROM product_variants WHERE product_id = @p_short AND color = 'Be'    AND size = '32');
SET @v_mu         := (SELECT id FROM product_variants WHERE product_id = @p_mu    AND color = 'Đen'   AND size = 'Free');
SET @v_tat        := (SELECT id FROM product_variants WHERE product_id = @p_tat   AND color = 'Trắng' AND size = 'Free');
SET @v_polo_m     := (SELECT id FROM product_variants WHERE product_id = @p_polo  AND color = 'Xanh Navy' AND size = 'M');
SET @v_hoodie_l   := (SELECT id FROM product_variants WHERE product_id = @p_hoodie AND color = 'Đen'  AND size = 'L');
SET @v_tote_kem   := (SELECT id FROM product_variants WHERE product_id = @p_tote  AND color = 'Kem'   AND size = 'Free');

-- ---------------------------------------------------------------- 5. Lich su dieu chinh ton kho mau (V6)
INSERT INTO inventory_adjustments (product_variant_id, delta, quantity_after, reason, created_at, created_by) VALUES
  (@v_ao_den_m,  15, 40, 'Demo: Nhập bổ sung lô hàng áo Airism Đen M',  NOW(6) - INTERVAL 5 DAY, @admin),
  (@v_khoac_l,   -3, 12, 'Demo: Xuất mẫu chụp ảnh lookbook',            NOW(6) - INTERVAL 4 DAY, @staff),
  (@v_jean_30,   10, 18, 'Demo: Nhập kho quần Jean Slim size 30',       NOW(6) - INTERVAL 3 DAY, @staff),
  (@v_polo_m,    20, 30, 'Demo: Nhập hàng đợt mới tháng 12',            NOW(6) - INTERVAL 2 DAY, @admin),
  (@v_hoodie_l,  -2, 16, 'Demo: Kiểm kê kho phát hiện lỗi đường may',   NOW(6) - INTERVAL 1 DAY, @staff);

-- ---------------------------------------------------------------- 6. Voucher va vi voucher cua khach (6 vouchers)
INSERT INTO vouchers (code, type, discount_value, max_discount_amount, min_order_amount,
                      start_date, end_date, is_active, usage_limit, used_count, claimed_count, created_at, created_by) VALUES
  ('DEMO10',    'PERCENT',      10,    50000,  200000, NOW(6) - INTERVAL 30 DAY, NOW(6) + INTERVAL 60 DAY, b'1', 100, 1, 1, NOW(6), 'demo'),
  ('DEMO50K',   'FIXED_AMOUNT', 50000, NULL,   300000, NOW(6) - INTERVAL 30 DAY, NOW(6) + INTERVAL 60 DAY, b'1', 100, 0, 1, NOW(6), 'demo'),
  ('DEMOSHIP',  'FREESHIP',     30000, NULL,        0, NOW(6) - INTERVAL 30 DAY, NOW(6) + INTERVAL 60 DAY, b'1', 100, 0, 0, NOW(6), 'demo'),
  ('DEMO20',    'PERCENT',      20,    80000,  500000, NOW(6) - INTERVAL 15 DAY, NOW(6) + INTERVAL 60 DAY, b'1', 200, 1, 1, NOW(6), 'demo'),
  ('DEMO100K',  'FIXED_AMOUNT', 100000,NULL,   800000, NOW(6) - INTERVAL 15 DAY, NOW(6) + INTERVAL 60 DAY, b'1',  50, 0, 0, NOW(6), 'demo'),
  ('DEMOVIP',   'PERCENT',      15,   120000, 1000000, NOW(6) - INTERVAL 10 DAY, NOW(6) + INTERVAL 60 DAY, b'1',  30, 0, 0, NOW(6), 'demo');

SET @vc10  := (SELECT id FROM vouchers WHERE code = 'DEMO10' ORDER BY id DESC LIMIT 1);
SET @vc50  := (SELECT id FROM vouchers WHERE code = 'DEMO50K' ORDER BY id DESC LIMIT 1);
SET @vc20  := (SELECT id FROM vouchers WHERE code = 'DEMO20' ORDER BY id DESC LIMIT 1);

-- Phieu DEMO10 va DEMO20 da dung; phieu DEMO50K con nguyen trong vi
INSERT INTO user_vouchers (user_id, voucher_id, claimed_at, used_at) VALUES
  (@cust, @vc10, NOW(6) - INTERVAL 5 DAY, NOW(6) - INTERVAL 2 DAY),
  (@cust, @vc50, NOW(6) - INTERVAL 4 DAY, NULL),
  (@cust, @vc20, NOW(6) - INTERVAL 6 DAY, NOW(6) - INTERVAL 5 DAY);

-- ---------------------------------------------------------------- 7. Don hang (12 don COD phu moi trang thai)
-- tong = tam tinh + phi van chuyen - giam gia - giam phi van chuyen
-- Cot idempotency_key bat dau bang "demo-" de lan chay sau xoa duoc.

-- D1 Cho xac nhan, co voucher DEMO10 (de thu canh bao mat voucher khi khach huy)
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

-- D8 Dang hoan hang: shop bao giao that bai, chua nhan lai hang (de thu "Da nhan hang hoan")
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

-- D10 Hoan tat co dung voucher DEMO20 (tam tinh 878.000 - giam 80.000 + phi 30.000 = 828.000)
INSERT INTO orders (user_id, status, total_amount, discount_amount, shipping_fee, shipping_discount, payment_method, tracking_code,
                    shipping_address_text, recipient_name, recipient_phone, voucher_id, idempotency_key, created_at, created_by)
VALUES (@cust, 'COMPLETED', 828000, 80000, 30000, 0, 'COD', 'GHN555666',
        '12 Lê Lợi, Quận 1, TP.HCM', 'Nguyễn An', '0901234567', @vc20, 'demo-order-10', NOW(6) - INTERVAL 14 DAY, @cemail);
SET @o10 := LAST_INSERT_ID();
INSERT INTO order_items (order_id, product_variant_id, quantity, unit_price) VALUES
  (@o10, @v_polo_m, 1, 329000), (@o10, @v_hoodie_l, 1, 549000);
INSERT INTO order_status_history (order_id, from_status, to_status, changed_by, changed_at) VALUES
  (@o10, NULL, 'PENDING_CONFIRMATION', @cemail, NOW(6) - INTERVAL 14 DAY),
  (@o10, 'PENDING_CONFIRMATION', 'AWAITING_PICKUP', @staff, NOW(6) - INTERVAL 14 DAY + INTERVAL 2 HOUR),
  (@o10, 'AWAITING_PICKUP', 'SHIPPING', @staff, NOW(6) - INTERVAL 13 DAY),
  (@o10, 'SHIPPING', 'DELIVERED', @staff, NOW(6) - INTERVAL 11 DAY),
  (@o10, 'DELIVERED', 'COMPLETED', @cemail, NOW(6) - INTERVAL 10 DAY);
INSERT INTO voucher_usages (voucher_id, user_id, order_id, used_at) VALUES (@vc20, @cust, @o10, NOW(6) - INTERVAL 14 DAY);

-- D11 Dang giao co tui tote + ao polo (tam tinh 518.000 + phi 30.000 = 548.000)
INSERT INTO orders (user_id, status, total_amount, discount_amount, shipping_fee, shipping_discount, payment_method, tracking_code,
                    shipping_address_text, recipient_name, recipient_phone, idempotency_key, created_at, created_by)
VALUES (@cust, 'SHIPPING', 548000, 0, 30000, 0, 'COD', 'GHN777888',
        '200 Pasteur, Quận 3, TP.HCM', 'Phạm Minh', '0933445566', 'demo-order-11', NOW(6) - INTERVAL 3 DAY, @cemail);
SET @o11 := LAST_INSERT_ID();
INSERT INTO order_items (order_id, product_variant_id, quantity, unit_price) VALUES
  (@o11, @v_polo_m, 1, 329000), (@o11, @v_tote_kem, 1, 189000);
INSERT INTO order_status_history (order_id, from_status, to_status, changed_by, changed_at) VALUES
  (@o11, NULL, 'PENDING_CONFIRMATION', @cemail, NOW(6) - INTERVAL 3 DAY),
  (@o11, 'PENDING_CONFIRMATION', 'AWAITING_PICKUP', @staff, NOW(6) - INTERVAL 3 DAY + INTERVAL 1 HOUR),
  (@o11, 'AWAITING_PICKUP', 'SHIPPING', @staff, NOW(6) - INTERVAL 2 DAY);

-- D12 Cho lay hang co ao hoodie (tam tinh 549.000 + phi 30.000 = 579.000)
INSERT INTO orders (user_id, status, total_amount, discount_amount, shipping_fee, shipping_discount, payment_method,
                    shipping_address_text, recipient_name, recipient_phone, idempotency_key, created_at, created_by)
VALUES (@cust, 'AWAITING_PICKUP', 579000, 0, 30000, 0, 'COD',
        '12 Lê Lợi, Quận 1, TP.HCM', 'Nguyễn An', '0901234567', 'demo-order-12', NOW(6) - INTERVAL 1 DAY, @cemail);
SET @o12 := LAST_INSERT_ID();
INSERT INTO order_items (order_id, product_variant_id, quantity, unit_price) VALUES
  (@o12, @v_hoodie_l, 1, 549000);
INSERT INTO order_status_history (order_id, from_status, to_status, changed_by, changed_at) VALUES
  (@o12, NULL, 'PENDING_CONFIRMATION', @cemail, NOW(6) - INTERVAL 1 DAY),
  (@o12, 'PENDING_CONFIRMATION', 'AWAITING_PICKUP', @staff, NOW(6) - INTERVAL 12 HOUR);
