#!/usr/bin/env python3
"""Generate the storefront demo seed.

Writes two things:

* ``backend/webApplication/demo/storefront-seed.sql`` - idempotent SQL that
  creates ~8 categories, ~15 tags, ~40 products, ~150 variants and one or two
  images per product. Rows use the ``seed-`` prefix so a second run replaces
  them instead of duplicating them.
* placeholder PNG files in ``backend/webApplication/uploads`` - the SQL points
  ``product_images.image_url`` at ``/uploads/<name>.png``.

The SQL is not a Flyway migration. Run it by hand against the dev database:

    python3 scripts/gen_seed.py
    mysql -u welo_user -p welo_db < backend/webApplication/demo/storefront-seed.sql

Options: ``--uploads DIR`` and ``--out FILE``.
"""

from __future__ import annotations

import argparse
import struct
import zlib
from pathlib import Path

REPO_ROOT = Path(__file__).resolve().parent.parent
DEFAULT_UPLOADS = REPO_ROOT / "backend" / "webApplication" / "uploads"
DEFAULT_OUT = REPO_ROOT / "backend" / "webApplication" / "demo" / "storefront-seed.sql"

PREFIX = "seed-"

CATEGORIES = [
    ("Áo thun", "seed-ao-thun", "Áo thun cotton, linen và thể thao cho mỗi ngày.", 1),
    ("Áo sơ mi", "seed-ao-so-mi", "Sơ mi công sở và sơ mi denim.", 2),
    ("Áo khoác", "seed-ao-khoac", "Khoác gió, khoác chống nắng và khoác dù.", 3),
    ("Quần jean", "seed-quan-jean", "Jean slim, straight và ống rộng.", 4),
    ("Quần short", "seed-quan-short", "Short kaki, short thun và short jean.", 5),
    ("Váy", "seed-vay", "Váy liền, váy suông và chân váy.", 6),
    ("Phụ kiện", "seed-phu-kien", "Mũ, tất, thắt lưng và túi vải.", 7),
    ("Giày", "seed-giay", "Giày sneaker, giày lười và dép.", 8),
]

# Names are seed-specific on purpose: tags.name is UNIQUE and a dev database may
# already hold a plain "Cotton" or "Linen" tag.
TAGS = [
    ("Cotton tự nhiên", "seed-cotton"),
    ("Linen thoáng", "seed-linen"),
    ("Denim", "seed-denim"),
    ("Kaki", "seed-kaki"),
    ("Thể thao", "seed-the-thao"),
    ("Công sở", "seed-cong-so"),
    ("Mùa hè", "seed-mua-he"),
    ("Mùa đông", "seed-mua-dong"),
    ("Unisex", "seed-unisex"),
    ("Cơ bản", "seed-basic"),
    ("Oversize", "seed-oversize"),
    ("Chống nắng", "seed-chong-nang"),
    ("Cao cấp", "seed-cao-cap"),
    ("Thoáng khí", "seed-thoang-khi"),
    ("Dễ phối", "seed-de-phoi"),
]

# name, slug, category slug, price, weight, material, description, tags, colours, sizes
PRODUCTS = [
    ("Áo thun Cotton Basic", "seed-ao-thun-cotton-basic", "seed-ao-thun", 199000, 220, "Cotton 100%",
     "Áo thun cổ tròn form vừa, cotton 100% thoáng mát, dễ phối với quần jean và short.",
     ["seed-cotton", "seed-basic", "seed-de-phoi"], ["Trắng", "Đen", "Xanh navy"], ["S", "M", "L", "XL"]),
    ("Áo thun Oversize nặng", "seed-ao-thun-oversize", "seed-ao-thun", 259000, 300, "Cotton 220gsm",
     "Form oversize rộng vai, vải dày vừa phải, giữ form tốt sau nhiều lần giặt.",
     ["seed-cotton", "seed-oversize", "seed-unisex"], ["Đen", "Be"], ["M", "L", "XL"]),
    ("Áo thun thể thao Airism", "seed-ao-thun-airism", "seed-ao-thun", 229000, 180, "Polyester pha spandex",
     "Vải co giãn hai chiều, thấm hút nhanh, phù hợp chạy bộ và tập gym.",
     ["seed-the-thao", "seed-thoang-khi"], ["Xám", "Xanh rêu"], ["S", "M", "L"]),
    ("Áo thun sọc ngang", "seed-ao-thun-soc", "seed-ao-thun", 219000, 210, "Cotton pha",
     "Sọc ngang bản vừa, cổ tròn bo nhẹ, mặc hằng ngày.",
     ["seed-cotton", "seed-mua-he"], ["Trắng", "Xanh"], ["S", "M", "L"]),
    ("Áo thun in hình", "seed-ao-thun-in-hinh", "seed-ao-thun", 239000, 230, "Cotton 100%",
     "Hình in lụa ở ngực trước, mực in mềm, không bong sau khi giặt máy.",
     ["seed-cotton", "seed-basic"], ["Đen", "Trắng"], ["M", "L", "XL"]),

    ("Sơ mi Oxford trắng", "seed-so-mi-oxford", "seed-ao-so-mi", 399000, 320, "Cotton Oxford",
     "Sơ mi Oxford cổ đức, form regular, dùng được cho công sở và đi chơi.",
     ["seed-cotton", "seed-cong-so"], ["Trắng", "Xanh nhạt"], ["S", "M", "L", "XL"]),
    ("Sơ mi linen tay dài", "seed-so-mi-linen", "seed-ao-so-mi", 459000, 280, "Linen 55% cotton 45%",
     "Linen thoáng khí, bề mặt vải tự nhiên, càng giặt càng mềm.",
     ["seed-linen", "seed-mua-he"], ["Be", "Trắng"], ["M", "L", "XL"]),
    ("Sơ mi denim", "seed-so-mi-denim", "seed-ao-so-mi", 499000, 420, "Denim 8oz",
     "Sơ mi denim hai túi ngực, có thể mặc ngoài như áo khoác mỏng.",
     ["seed-denim", "seed-cao-cap"], ["Xanh đậm"], ["M", "L"]),
    ("Sơ mi sọc công sở", "seed-so-mi-soc", "seed-ao-so-mi", 379000, 300, "Cotton pha",
     "Sọc dọc mảnh, cổ bẻ, tay dài, phù hợp môi trường văn phòng.",
     ["seed-cong-so", "seed-cotton"], ["Xanh", "Trắng"], ["S", "M", "L"]),
    ("Sơ mi ngắn tay", "seed-so-mi-ngan-tay", "seed-ao-so-mi", 329000, 260, "Cotton pha",
     "Tay ngắn, form suông nhẹ, mặc mùa hè.",
     ["seed-mua-he", "seed-basic"], ["Trắng", "Xanh"], ["M", "L", "XL"]),

    ("Áo khoác gió", "seed-ao-khoac-gio", "seed-ao-khoac", 599000, 450, "Polyester chống nước nhẹ",
     "Khoác gió hai lớp, có mũ, chống nước nhẹ, gấp gọn vào túi.",
     ["seed-chong-nang", "seed-the-thao"], ["Đen", "Xanh rêu"], ["M", "L", "XL"]),
    ("Áo khoác chống nắng", "seed-ao-khoac-chong-nang", "seed-ao-khoac", 449000, 260, "Vải UV 50+",
     "Chống tia UV, mỏng nhẹ, có túi hai bên và mũ đi kèm.",
     ["seed-chong-nang", "seed-mua-he"], ["Hồng", "Trắng"], ["S", "M", "L"]),
    ("Áo khoác dù", "seed-ao-khoac-du", "seed-ao-khoac", 699000, 620, "Dù hai lớp",
     "Khoác dù giữ ấm, lót trong mềm, dùng cho mùa đông.",
     ["seed-mua-dong", "seed-cao-cap"], ["Đen", "Nâu"], ["M", "L", "XL"]),
    ("Áo khoác denim", "seed-ao-khoac-denim", "seed-ao-khoac", 749000, 700, "Denim 12oz",
     "Khoác denim cổ điển, form vừa, có hai túi ngực.",
     ["seed-denim", "seed-cao-cap"], ["Xanh nhạt"], ["M", "L"]),
    ("Áo khoác bomber", "seed-ao-khoac-bomber", "seed-ao-khoac", 799000, 680, "Polyester pha cotton",
     "Bomber bo chun ở cổ, tay và gấu, lót trong trơn.",
     ["seed-mua-dong", "seed-unisex"], ["Đen", "Xám"], ["M", "L", "XL"]),

    ("Quần jean slim", "seed-quan-jean-slim", "seed-quan-jean", 499000, 600, "Denim co giãn",
     "Jean slim co giãn nhẹ, ôm vừa chân, không bó.",
     ["seed-denim", "seed-basic"], ["Xanh đậm", "Đen"], ["29", "30", "31", "32"]),
    ("Quần jean straight", "seed-quan-jean-straight", "seed-quan-jean", 549000, 640, "Denim 12oz",
     "Ống thẳng cổ điển, cạp trung, phù hợp nhiều dáng người.",
     ["seed-denim", "seed-de-phoi"], ["Xanh nhạt"], ["30", "31", "32", "34"]),
    ("Quần jean ống rộng", "seed-quan-jean-ong-rong", "seed-quan-jean", 599000, 700, "Denim 12oz",
     "Ống rộng, cạp cao, form suông thoải mái.",
     ["seed-denim", "seed-oversize"], ["Xanh nhạt", "Đen"], ["28", "30", "32"]),
    ("Quần jean rách gối", "seed-quan-jean-rach", "seed-quan-jean", 579000, 620, "Denim co giãn",
     "Chi tiết rách gối xử lý thủ công, form slim.",
     ["seed-denim", "seed-mua-he"], ["Xanh"], ["30", "31", "32"]),
    ("Quần jean nữ cạp cao", "seed-quan-jean-nu", "seed-quan-jean", 529000, 580, "Denim co giãn",
     "Cạp cao tôn dáng, ống ôm nhẹ, dài mắt cá chân.",
     ["seed-denim", "seed-cao-cap"], ["Xanh đậm"], ["26", "27", "28", "29"]),

    ("Quần short kaki", "seed-quan-short-kaki", "seed-quan-short", 299000, 340, "Kaki cotton",
     "Short kaki dài trên gối, có hai túi chéo và một túi sau.",
     ["seed-kaki", "seed-mua-he"], ["Be", "Đen"], ["29", "30", "31", "32"]),
    ("Quần short thun", "seed-quan-short-thun", "seed-quan-short", 199000, 220, "Cotton pha",
     "Short thun bo chun, mặc ở nhà hoặc đi tập.",
     ["seed-the-thao", "seed-thoang-khi"], ["Xám", "Đen"], ["M", "L", "XL"]),
    ("Quần short jean", "seed-quan-short-jean", "seed-quan-short", 349000, 380, "Denim",
     "Short jean rách nhẹ, cạp trung, mặc mùa hè.",
     ["seed-denim", "seed-mua-he"], ["Xanh nhạt"], ["30", "31", "32"]),
    ("Quần short thể thao", "seed-quan-short-the-thao", "seed-quan-short", 259000, 180, "Polyester",
     "Vải nhẹ, khô nhanh, có lót trong.",
     ["seed-the-thao", "seed-thoang-khi"], ["Đen", "Xanh"], ["M", "L", "XL"]),
    ("Quần short linen", "seed-quan-short-linen", "seed-quan-short", 319000, 240, "Linen pha",
     "Linen thoáng, lưng thun, dây rút.",
     ["seed-linen", "seed-mua-he"], ["Trắng", "Be"], ["M", "L"]),

    ("Váy liền suông", "seed-vay-lien-suong", "seed-vay", 549000, 320, "Cotton pha",
     "Váy liền form suông, dài ngang gối, có túi hai bên.",
     ["seed-cotton", "seed-de-phoi"], ["Đen", "Be"], ["S", "M", "L"]),
    ("Váy linen mùa hè", "seed-vay-linen", "seed-vay", 599000, 300, "Linen 100%",
     "Váy linen dáng chữ A, thoáng khí, phù hợp đi biển.",
     ["seed-linen", "seed-mua-he"], ["Trắng", "Xanh nhạt"], ["S", "M", "L"]),
    ("Chân váy chữ A", "seed-chan-vay-chu-a", "seed-vay", 399000, 260, "Kaki pha",
     "Chân váy chữ A lưng cao, khóa kéo bên hông.",
     ["seed-kaki", "seed-cong-so"], ["Đen", "Nâu"], ["S", "M", "L"]),
    ("Váy công sở", "seed-vay-cong-so", "seed-vay", 649000, 340, "Vải tuyết mưa",
     "Váy bút chì dài qua gối, có xẻ sau, phù hợp văn phòng.",
     ["seed-cong-so", "seed-cao-cap"], ["Đen", "Xám"], ["S", "M", "L"]),
    ("Váy hoa nhí", "seed-vay-hoa-nhi", "seed-vay", 479000, 280, "Voan pha cotton",
     "Họa tiết hoa nhí, tay bồng nhẹ, có lót trong.",
     ["seed-mua-he", "seed-de-phoi"], ["Hồng", "Trắng"], ["S", "M"]),

    ("Mũ lưỡi trai", "seed-mu-luoi-trai", "seed-phu-kien", 149000, 120, "Cotton",
     "Mũ lưỡi trai sáu múi, khóa kim loại điều chỉnh phía sau.",
     ["seed-cotton", "seed-unisex"], ["Đen", "Trắng"], ["Free"]),
    ("Mũ bucket", "seed-mu-bucket", "seed-phu-kien", 179000, 140, "Cotton pha",
     "Mũ bucket vành mềm, gấp gọn được.",
     ["seed-cotton", "seed-mua-he"], ["Be", "Đen"], ["Free"]),
    ("Tất cổ cao", "seed-tat-co-cao", "seed-phu-kien", 59000, 60, "Cotton pha",
     "Tất cổ cao, bo chun vừa, bán theo đôi.",
     ["seed-cotton", "seed-basic"], ["Trắng", "Đen"], ["Free"]),
    ("Thắt lưng da", "seed-that-lung-da", "seed-phu-kien", 349000, 200, "Da bò thật",
     "Thắt lưng da bản 3 cm, khóa kim loại mờ.",
     ["seed-cao-cap", "seed-cong-so"], ["Nâu", "Đen"], ["Free"]),
    ("Túi vải canvas", "seed-tui-canvas", "seed-phu-kien", 259000, 260, "Canvas 12oz",
     "Túi tote canvas, quai dài, đựng vừa laptop 14 inch.",
     ["seed-cotton", "seed-unisex"], ["Trắng", "Đen"], ["Free"]),

    ("Giày sneaker trắng", "seed-giay-sneaker-trang", "seed-giay", 899000, 700, "Da tổng hợp",
     "Sneaker cổ thấp, đế cao su, dễ phối với mọi trang phục.",
     ["seed-basic", "seed-de-phoi"], ["Trắng"], ["39", "40", "41", "42"]),
    ("Giày lười", "seed-giay-luoi", "seed-giay", 749000, 620, "Da lộn",
     "Giày lười không dây, đế mềm, đi làm hằng ngày.",
     ["seed-cong-so", "seed-cao-cap"], ["Nâu", "Đen"], ["39", "40", "41"]),
    ("Dép quai ngang", "seed-dep-quai-ngang", "seed-giay", 249000, 300, "EVA",
     "Dép quai ngang, chống trượt, đi trong nhà hoặc ra phố.",
     ["seed-mua-he", "seed-basic"], ["Đen", "Xanh"], ["39", "40", "41", "42"]),
    ("Giày chạy bộ", "seed-giay-chay-bo", "seed-giay", 1290000, 560, "Lưới thoáng khí",
     "Đế giảm chấn, lưới thoáng, phù hợp chạy 5-10 km.",
     ["seed-the-thao", "seed-thoang-khi"], ["Xám", "Xanh"], ["40", "41", "42", "43"]),
    ("Giày cao gót 5 cm", "seed-giay-cao-got", "seed-giay", 699000, 480, "Da tổng hợp",
     "Gót 5 cm, mũi nhọn, lót đệm êm.",
     ["seed-cong-so", "seed-cao-cap"], ["Đen", "Be"], ["36", "37", "38", "39"]),
]

# Solid colours for the placeholder images, cycled per product.
PALETTE = [
    (0xE6, 0x00, 0x12), (0x1F, 0x29, 0x37), (0x37, 0x41, 0x51), (0x6B, 0x72, 0x80),
    (0x9C, 0xA3, 0xAF), (0xD1, 0xD5, 0xDB), (0x0E, 0x74, 0x90), (0x15, 0x80, 0x3D),
    (0x92, 0x40, 0x0E), (0x7C, 0x2D, 0x12),
]


def write_png(path: Path, rgb: tuple[int, int, int], width: int = 600, height: int = 800) -> int:
    """Write a solid-colour PNG and return its size in bytes."""
    r, g, b = rgb
    band = bytes([max(r - 30, 0), max(g - 30, 0), max(b - 30, 0)])
    rows = bytearray()
    for y in range(height):
        rows.append(0)  # filter type: none
        colour = band if y > height * 0.8 else bytes([r, g, b])
        rows.extend(colour * width)

    def chunk(kind: bytes, data: bytes) -> bytes:
        return (
            struct.pack(">I", len(data))
            + kind
            + data
            + struct.pack(">I", zlib.crc32(kind + data) & 0xFFFFFFFF)
        )

    png = b"\x89PNG\r\n\x1a\n"
    png += chunk(b"IHDR", struct.pack(">IIBBBBB", width, height, 8, 2, 0, 0, 0))
    png += chunk(b"IDAT", zlib.compress(bytes(rows), 9))
    png += chunk(b"IEND", b"")
    path.write_bytes(png)
    return len(png)


def sql_quote(value: str) -> str:
    return "'" + value.replace("\\", "\\\\").replace("'", "''") + "'"


def build_sql(uploads: Path) -> str:
    lines: list[str] = []
    add = lines.append

    add("-- storefront-seed.sql: generated by scripts/gen_seed.py - do not edit by hand.")
    add("--")
    add("-- Not a Flyway migration. Run it by hand against the dev database:")
    add("--   mysql -u welo_user -p welo_db < backend/webApplication/demo/storefront-seed.sql")
    add("--")
    add("-- Every row uses the 'seed-' prefix, so a second run replaces the demo data")
    add("-- instead of duplicating it. Placeholder images must exist in the uploads")
    add("-- directory (the generator writes them next to this file's output).")
    add("")
    add("SET NAMES utf8mb4;")
    add("")
    add("-- 0. Remove the previous seed run (products cascade to variants, images, tags).")
    add("DELETE FROM products WHERE slug LIKE 'seed-%';")
    add("DELETE FROM categories WHERE slug LIKE 'seed-%';")
    tag_names = ", ".join(sql_quote(name) for name, _ in TAGS)
    add(f"DELETE FROM tags WHERE slug LIKE 'seed-%' OR name IN ({tag_names});")
    add("")

    add("-- 1. Categories")
    add("INSERT INTO categories (name, slug, description, display_order, is_active, created_at, created_by) VALUES")
    rows = [
        f"  ({sql_quote(name)}, {sql_quote(slug)}, {sql_quote(desc)}, {order}, b'1', NOW(6), 'seed')"
        for name, slug, desc, order in CATEGORIES
    ]
    add(",\n".join(rows) + ";")
    add("")

    add("-- 2. Tags")
    add("INSERT INTO tags (name, slug, created_at, created_by) VALUES")
    rows = [f"  ({sql_quote(name)}, {sql_quote(slug)}, NOW(6), 'seed')" for name, slug in TAGS]
    add(",\n".join(rows) + ";")
    add("")

    add("-- 3. Products, variants, images and tags")
    image_count = 0
    variant_count = 0
    for index, product in enumerate(PRODUCTS):
        (name, slug, category_slug, price, weight, material, description, tag_slugs,
         colours, sizes) = product
        add("")
        add(f"-- {name}")
        add(
            "INSERT INTO products (name, slug, description, brand, material, base_price,"
            " weight_grams, is_active, category_id, created_at, created_by) VALUES"
        )
        add(
            f"  ({sql_quote(name)}, {sql_quote(slug)}, {sql_quote(description)}, 'WELO',"
            f" {sql_quote(material)}, {price}, {weight}, b'1',"
            f" (SELECT id FROM categories WHERE slug = {sql_quote(category_slug)}), NOW(6), 'seed');"
        )
        add(f"SET @p := (SELECT id FROM products WHERE slug = {sql_quote(slug)});")

        variant_rows = []
        for colour in colours:
            for size in sizes:
                stock = 0 if (index + len(colour) + len(size)) % 17 == 0 else 5 + (index * 3 + len(size)) % 40
                variant_rows.append(f"  (@p, {sql_quote(colour)}, {sql_quote(size)}, {stock}, 0)")
        variant_count += len(variant_rows)
        add("INSERT INTO product_variants (product_id, color, size, stock_quantity, version) VALUES")
        add(",\n".join(variant_rows) + ";")

        colour = PALETTE[index % len(PALETTE)]
        file_name = f"{PREFIX}{slug.removeprefix(PREFIX)}.png"
        size_bytes = write_png(uploads / file_name, colour)
        image_count += 1
        add(
            "INSERT INTO product_images (product_id, object_key, image_url, original_filename,"
            " content_type, size_bytes, is_primary, display_order, created_at, created_by) VALUES"
        )
        add(
            f"  (@p, {sql_quote(file_name)}, {sql_quote('/uploads/' + file_name)},"
            f" {sql_quote(file_name)}, 'image/png', {size_bytes}, b'1', 0, NOW(6), 'seed');"
        )

        if index % 4 == 0:
            second = PALETTE[(index + 3) % len(PALETTE)]
            second_name = f"{PREFIX}{slug.removeprefix(PREFIX)}-2.png"
            second_size = write_png(uploads / second_name, second)
            image_count += 1
            add(
                "INSERT INTO product_images (product_id, object_key, image_url, original_filename,"
                " content_type, size_bytes, is_primary, display_order, created_at, created_by) VALUES"
            )
            add(
                f"  (@p, {sql_quote(second_name)}, {sql_quote('/uploads/' + second_name)},"
                f" {sql_quote(second_name)}, 'image/png', {second_size}, b'0', 1, NOW(6), 'seed');"
            )

        add("INSERT INTO product_tags (product_id, tag_id) VALUES")
        tag_rows = [
            f"  (@p, (SELECT id FROM tags WHERE slug = {sql_quote(tag_slug)}))" for tag_slug in tag_slugs
        ]
        add(",\n".join(tag_rows) + ";")

    add("")
    add("-- 4. Quick check")
    add("SELECT COUNT(*) AS products FROM products WHERE slug LIKE 'seed-%';")
    add("SELECT COUNT(*) AS variants FROM product_variants v JOIN products p ON p.id = v.product_id"
        " WHERE p.slug LIKE 'seed-%';")
    add("SELECT COUNT(*) AS images FROM product_images i JOIN products p ON p.id = i.product_id"
        " WHERE p.slug LIKE 'seed-%';")
    add("")

    print(f"products={len(PRODUCTS)} variants={variant_count} images={image_count}")
    return "\n".join(lines)


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--uploads", type=Path, default=DEFAULT_UPLOADS)
    parser.add_argument("--out", type=Path, default=DEFAULT_OUT)
    args = parser.parse_args()

    args.uploads.mkdir(parents=True, exist_ok=True)
    args.out.parent.mkdir(parents=True, exist_ok=True)
    args.out.write_text(build_sql(args.uploads), encoding="utf-8")
    print(f"wrote {args.out}")
    print(f"images in {args.uploads}")


if __name__ == "__main__":
    main()
