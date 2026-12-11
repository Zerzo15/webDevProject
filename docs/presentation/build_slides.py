"""Build the WELO demo deck (red/white, 16:9, all text >= 24 pt).
Run: python build_slides.py  ->  WELO_Demo_Presentation.pptx
"""
from pptx import Presentation
from pptx.util import Inches, Pt, Emu
from pptx.dml.color import RGBColor
from pptx.enum.shapes import MSO_SHAPE, MSO_CONNECTOR
from pptx.enum.text import PP_ALIGN, MSO_ANCHOR
from pptx.oxml.ns import qn
from lxml import etree

RED = RGBColor(0xD9, 0x00, 0x1B)
DARK_RED = RGBColor(0xA8, 0x00, 0x15)
INK = RGBColor(0x1A, 0x1A, 0x1A)
GREY = RGBColor(0x6B, 0x6B, 0x6B)
LIGHT = RGBColor(0xF4, 0xF4, 0xF4)
WHITE = RGBColor(0xFF, 0xFF, 0xFF)
PINK = RGBColor(0xFD, 0xE8, 0xEA)
FONT = "Arial"
MONO = "Menlo"

prs = Presentation()
prs.slide_width = Inches(17.78)
prs.slide_height = Inches(10)
W, H = 17.78, 10
BLANK = prs.slide_layouts[6]


def box(s, x, y, w, h, fill=None, line=None, shape=MSO_SHAPE.RECTANGLE, lw=1.5):
    sh = s.shapes.add_shape(shape, Inches(x), Inches(y), Inches(w), Inches(h))
    if fill is None:
        sh.fill.background()
    else:
        sh.fill.solid()
        sh.fill.fore_color.rgb = fill
    if line is None:
        sh.line.fill.background()
    else:
        sh.line.color.rgb = line
        sh.line.width = Pt(lw)
    sh.shadow.inherit = False
    return sh


def text(s, x, y, w, h, runs, size=26, color=INK, bold=False, align=PP_ALIGN.LEFT,
         anchor=MSO_ANCHOR.TOP, font=FONT, spacing=1.1, margin=0.08):
    """runs: str | list of paragraphs; paragraph = str | list of (text, {opts})"""
    tb = s.shapes.add_textbox(Inches(x), Inches(y), Inches(w), Inches(h))
    tf = tb.text_frame
    tf.word_wrap = True
    tf.vertical_anchor = anchor
    tf.margin_left = tf.margin_right = Inches(margin)
    tf.margin_top = tf.margin_bottom = Inches(0.04)
    paras = runs if isinstance(runs, list) else [runs]
    for i, p in enumerate(paras):
        para = tf.paragraphs[0] if i == 0 else tf.add_paragraph()
        para.alignment = align
        para.line_spacing = spacing
        parts = p if isinstance(p, list) else [(p, {})]
        for t, o in parts:
            r = para.add_run()
            r.text = t
            r.font.name = o.get("font", font)
            r.font.size = Pt(max(24, o.get("size", size)))
            r.font.bold = o.get("bold", bold)
            r.font.color.rgb = o.get("color", color)
    return tb


def arrow(s, x1, y1, x2, y2, color=RED, w=3):
    c = s.shapes.add_connector(MSO_CONNECTOR.STRAIGHT, Inches(x1), Inches(y1), Inches(x2), Inches(y2))
    c.line.color.rgb = color
    c.line.width = Pt(w)
    ln = c.line._get_or_add_ln()
    tail = etree.SubElement(ln, qn("a:tailEnd"))
    tail.set("type", "triangle")
    return c


def line(s, x1, y1, x2, y2, color=GREY, w=2.5):
    c = s.shapes.add_connector(MSO_CONNECTOR.STRAIGHT, Inches(x1), Inches(y1), Inches(x2), Inches(y2))
    c.line.color.rgb = color
    c.line.width = Pt(w)
    return c


def new_slide(title, n, notes="", dark=False):
    s = prs.slides.add_slide(BLANK)
    bg = s.background.fill
    bg.solid()
    bg.fore_color.rgb = RED if dark else WHITE
    if not dark:
        box(s, 0, 0, W, 0.28, fill=RED)
        text(s, 0.8, 0.5, 16.2, 1.1, title, size=46, bold=True, anchor=MSO_ANCHOR.MIDDLE)
        text(s, 0.8, 9.3, 4, 0.55, [[("WELO", {"bold": True, "color": RED}), ("  ·  Team 03", {"color": GREY})]], size=24)
        text(s, 15.4, 9.3, 1.6, 0.55, f"{n:02d}", size=24, color=GREY, align=PP_ALIGN.RIGHT)
    if notes:
        s.notes_slide.notes_text_frame.text = notes
    return s


def code_panel(s, x, y, w, h, code, size=24):
    box(s, x, y, w, h, fill=INK)
    box(s, x, y, 0.12, h, fill=RED)
    lines = code.strip("\n").split("\n")
    paras = []
    for ln_ in lines:
        color = RGBColor(0x8A, 0x8A, 0x8A) if ln_.strip().startswith("//") else WHITE
        paras.append([(ln_ if ln_ else " ", {"font": MONO, "color": color, "size": size})])
    text(s, x + 0.3, y + 0.2, w - 0.45, h - 0.3, paras, size=size, font=MONO, spacing=1.12)


# ---------------------------------------------------------------- 1 TITLE
s = new_slide("", 1, dark=True, notes=(
    "[~15 s | Kiet] Hello, we are Team 03. Our project is WELO, a fashion e-commerce web app inspired by "
    "UNIQLO's clean style. I do the backend, Quang does security, Nguyen does the frontend. "
    "Every member speaks and every member demos one part."))
box(s, 0, 0, 0.5, H, fill=WHITE)
text(s, 1.2, 0.6, 15, 0.6, "INTERNATIONAL UNIVERSITY, VNU-HCM  ·  WEB APPLICATION DEVELOPMENT  ·  TEAM 03", size=24, color=WHITE, bold=True)
text(s, 1.2, 1.3, 12, 2.4, "WELO", size=130, color=WHITE, bold=True, font=FONT)
text(s, 1.2, 3.6, 15.5, 1.6, ["E-commerce website with automatic styling", "based on personal context"], size=36, color=WHITE)
members = [
    ("Võ Hoàng Tuấn Kiệt", "ITITIU24032", "BACKEND", "Cart, checkout, orders, vouchers"),
    ("Võ Văn Minh Quang", "ITITIU24050", "SECURITY", "OTP, JWT, RBAC, cleanup job, deploy"),
    ("Lương Trịnh Nguyên", "ITITIU24040", "FRONTEND", "Storefront, admin UI, product images"),
]
for i, (nm, sid, role, part) in enumerate(members):
    x = 1.2 + i * 5.2
    box(s, x, 5.5, 4.9, 3.5, fill=WHITE)
    box(s, x, 5.5, 4.9, 0.14, fill=INK)
    text(s, x + 0.15, 5.75, 4.6, 0.5, role, size=24, color=RED, bold=True)
    text(s, x + 0.15, 6.25, 4.6, 0.95, nm, size=28, bold=True)
    text(s, x + 0.15, 7.15, 4.6, 0.5, sid, size=24, color=GREY)
    text(s, x + 0.15, 7.65, 4.6, 1.2, part, size=24)

# ---------------------------------------------------------------- 2 PROBLEM & USERS
s = new_slide("Problem and users", 2, notes=(
    "[~35 s | Nguyen] Problem in one sentence: a small fashion shop needs an online store with live stock, "
    "safe checkout and tools for staff. Customer buys; Staff processes orders and stock; Admin manages users, "
    "catalog and vouchers. Guests can only browse. Each role sees different menus and the backend enforces it."))
box(s, 0.8, 1.8, 16.2, 1.5, fill=PINK)
box(s, 0.8, 1.8, 0.14, 1.5, fill=RED)
text(s, 1.2, 1.8, 15.6, 1.5,
     "Shoppers struggle to pick clothes that fit their body and occasion; shops need live stock and safe checkout.",
     size=32, bold=True, anchor=MSO_ANCHOR.MIDDLE)
roles = [
    ("CUSTOMER", ["Browse, search, filter", "Body profile (for styling)", "Cart + voucher wallet", "COD checkout"]),
    ("STAFF", ["Confirm / ship orders", "Cancel + return flow", "Adjust stock", "Cannot manage users"]),
    ("ADMIN", ["Everything staff can", "Users: create, role, delete", "Products, categories, vouchers", "Image upload + trash"]),
]
for i, (r, feats) in enumerate(roles):
    x = 0.8 + i * 5.5
    box(s, x, 3.7, 5.2, 5.3, fill=LIGHT)
    box(s, x, 3.7, 5.2, 0.85, fill=RED if r != "STAFF" else INK)
    text(s, x, 3.7, 5.2, 0.85, r, size=30, bold=True, color=WHITE, align=PP_ALIGN.CENTER, anchor=MSO_ANCHOR.MIDDLE)
    text(s, x + 0.2, 4.7, 4.8, 4.2, [[("•  ", {"color": RED, "bold": True}), (f, {})] for f in feats],
         size=26, spacing=1.35)

# ---------------------------------------------------------------- 3 ARCHITECTURE
s = new_slide("Architecture and technology", 3, notes=(
    "[~50 s | Nguyen then Kiet] Nguyen: the browser runs a React + TypeScript single page app built with Vite and styled "
    "with Tailwind. Nginx serves it and proxies /api so cookies and CSRF tokens stay same-origin. "
    "Kiet: the Spring Boot 4 / Java 21 API talks to MySQL 8, schema versioned by Flyway. Product images go to "
    "Supabase Storage; OTP emails go through a Google Apps Script relay because Railway blocks SMTP ports."))
cols = [
    ("BROWSER", "React 19 + TypeScript\nVite + Tailwind", "Typed, reusable components, fast builds"),
    ("SERVER", "Spring Boot 4\nJava 21 + Spring Security", "Built-in auth, JPA, scheduling"),
    ("DATABASE", "MySQL 8\n+ Flyway migrations", "Relational integrity, versioned schema"),
]
for i, (h_, tech, why) in enumerate(cols):
    x = 0.8 + i * 5.8
    box(s, x, 1.9, 4.6, 3.6, fill=WHITE, line=RED, lw=3)
    box(s, x, 1.9, 4.6, 0.75, fill=RED)
    text(s, x, 1.9, 4.6, 0.75, h_, size=28, bold=True, color=WHITE, align=PP_ALIGN.CENTER, anchor=MSO_ANCHOR.MIDDLE)
    text(s, x + 0.1, 2.75, 4.4, 1.1, tech.split("\n"), size=26, bold=True)
    text(s, x + 0.1, 3.95, 4.4, 1.5, [[("Why: ", {"color": RED, "bold": True}), (why, {})]], size=24)
    if i < 2:
        arrow(s, x + 4.65, 3.7, x + 5.75, 3.7)
        arrow(s, x + 5.75, 4.2, x + 4.65, 4.2, color=INK)
side = [
    ("SUPABASE STORAGE", "Product images", "Free public bucket", 2.6),
    ("MAIL RELAY", "Google Apps Script → Gmail", "OTP: Railway blocks SMTP", 8.8),
]
for h_, t1, why, x in side:
    box(s, x, 6.3, 6.2, 2.4, fill=LIGHT, line=GREY, lw=1.5)
    text(s, x + 0.1, 6.35, 6.0, 0.55, h_, size=26, bold=True, color=RED)
    text(s, x + 0.1, 6.95, 6.0, 0.55, t1, size=26, bold=True)
    text(s, x + 0.1, 7.55, 6.0, 1.0, [[("Why: ", {"color": RED, "bold": True}), (why, {})]], size=24)
    arrow(s, 8.9, 5.55, x + 3.1, 6.25)
text(s, 0.8, 8.8, 16.2, 0.5, "Docker · Railway: frontend, backend, MySQL · Nginx proxies /api (same-origin cookies)",
     size=24, color=GREY, align=PP_ALIGN.CENTER)

# ---------------------------------------------------------------- 4 ER DIAGRAM
s = new_slide("Database: main tables", 4, notes=(
    "[~35 s | Kiet] 17 core tables, migrations V1-V7 in Flyway. Main chains: categories -> products -> product_variants; "
    "users -> orders -> order_items -> product_variants; vouchers are claimed into a user wallet and used in orders. "
    "Junction tables: cart_items, order_items, product_tags. order_items.unit_price is a snapshot so old orders never change. "
    "Soft delete with deleted_at on core tables."))
BW, BH = 4.6, 1.55
xs = [0.8, 6.6, 12.4]
ys = [1.8, 4.2, 6.6]


def table(s, c, r, name, keys, accent=RED):
    x, y = xs[c], ys[r]
    box(s, x, y, BW, BH, fill=WHITE, line=accent, lw=3)
    box(s, x, y, BW, 0.6, fill=accent)
    text(s, x, y, BW, 0.6, name, size=26, bold=True, color=WHITE, align=PP_ALIGN.CENTER, anchor=MSO_ANCHOR.MIDDLE)
    text(s, x + 0.1, y + 0.65, BW - 0.2, 0.85, keys, size=24, align=PP_ALIGN.CENTER, anchor=MSO_ANCHOR.MIDDLE)


table(s, 0, 0, "categories", "name, parent_id")
table(s, 1, 0, "products", "name, price, brand")
table(s, 2, 0, "product_variants", "size, color, stock")
table(s, 0, 1, "users", "email, role, password", INK)
table(s, 1, 1, "orders", "status, total, address", INK)
table(s, 2, 1, "order_items", "quantity, unit_price", INK)
table(s, 0, 2, "otp · refresh_tokens", "expires_at", GREY)
table(s, 1, 2, "vouchers", "type, value, limit", RED)
table(s, 2, 2, "user_vouchers", "claimed, used_at", RED)
cy = lambda r: ys[r] + BH / 2
gx = lambda c: xs[c] + BW  # right edge
for r in range(3):
    pass
# horizontal links
for (c, r, lab) in [(0, 0, "1:N"), (1, 0, "1:N"), (0, 1, "1:N"), (1, 1, "1:N"), (1, 2, "1:N")]:
    line(s, gx(c), cy(r), xs[c + 1], cy(r))
    text(s, gx(c), cy(r) - 0.55, 1.2, 0.5, lab, size=24, color=RED, bold=True, align=PP_ALIGN.CENTER)
# vertical links
for (c, r1, r2, lab) in [(2, 0, 1, "1:N"), (0, 1, 2, "1:N"), (1, 1, 2, "1:N")]:
    xm = xs[c] + BW / 2 if c != 1 else xs[c] + BW / 2
    line(s, xm, ys[r1] + BH, xm, ys[r2])
    text(s, xm + 0.1, (ys[r1] + BH + ys[r2]) / 2 - 0.25, 1.0, 0.5, lab, size=24, color=RED, bold=True)
text(s, 0.8, 8.5, 16.2, 0.7,
     "17 tables · 3 junction tables (cart_items, order_items, product_tags) · price snapshot in order_items",
     size=24, color=GREY, align=PP_ALIGN.CENTER)

# ---------------------------------------------------------------- 5 TECHNICAL HIGHLIGHT
s = new_slide("Technical highlight: no overselling", 5, notes=(
    "[~70 s | Kiet] Hardest problem: two customers buy the last item at the same time. Read-then-write is racy. "
    "Our fix: ONE conditional UPDATE does the check and the subtract together; the database locks the row. "
    "If 0 rows changed, stock was not enough, we throw InsufficientStockException. The whole checkout, "
    "price re-check, stock, voucher, order, items, history, is ONE @Transactional so any error rolls everything back. "
    "File: Repository/ProductVariantRepo.java, Service/order/OrderPlacementService.java."))
code_panel(s, 0.8, 1.8, 10.9, 5.6, '''// ProductVariantRepo
@Query("""
  update ProductVariant v
  set v.stockQuantity = v.stockQuantity - :qty
  where v.id = :id and v.stockQuantity >= :qty
""")
int decreaseStock(long id, int qty);

// InventoryServiceImpl.decrease
if (variantRepo.decreaseStock(id, qty) == 0)
  throw new InsufficientStockException(id);''')
text(s, 12.1, 1.8, 4.9, 0.6, "WHY IT WORKS", size=28, bold=True, color=RED)
text(s, 12.1, 2.45, 4.9, 5.0, [
    [("0 rows changed", {"bold": True}), (" = not enough stock", {})],
    [("DB locks the row: ", {"bold": True}), ("no race, no overselling", {})],
    [("@Transactional: ", {"bold": True}), ("any error rolls back stock + voucher", {})],
], size=26, spacing=1.2)
box(s, 0.8, 7.7, 16.2, 1.3, fill=PINK)
box(s, 0.8, 7.7, 0.14, 1.3, fill=RED)
text(s, 1.2, 7.7, 15.6, 1.3, [[("Business flow: ", {"bold": True, "color": RED}),
                               ("cart → price check → stock → voucher → order → status history", {})]],
     size=28, anchor=MSO_ANCHOR.MIDDLE)

# ---------------------------------------------------------------- 6 SECURITY
s = new_slide("Security: OTP lifecycle + cleanup", 6, notes=(
    "[~35 s | Quang] Security measure we name: passwords hashed with BCrypt cost 12, and role checks with @PreAuthorize on every "
    "admin endpoint; the UI hiding buttons is not trusted. OTP codes expire in 5 minutes with max 5 attempts. "
    "Because expired OTPs and refresh tokens pile up, a scheduled job deletes them every night at 03:00 UTC. "
    "Also: rotating HttpOnly SameSite=Strict refresh cookie, CSRF token, login rate limit (429), and uploaded images are "
    "checked by file signature, 2 MB max. File: Service/CleanupJobService.java."))
code_panel(s, 0.8, 1.8, 9.2, 5.3, '''@Scheduled(cron = "${app.cleanup.cron}")
@Transactional
public void purgeExpiredTokens() {
  Instant now = Instant.now();
  int otps = otpRepo
      .deleteByExpiresAtBefore(now);
  int tokens = refreshTokenRepo
      .deleteByExpiresAtBefore(now);
  log.info("removed {} OTP, {} tokens",
      otps, tokens);
}''')
text(s, 10.4, 1.8, 6.6, 0.6, "MEASURES BUILT", size=28, bold=True, color=RED)
meas = [
    ("BCrypt cost 12", True), ("@PreAuthorize role checks", True),
    ("JWT + rotating refresh cookie", False), ("CSRF token on every write", False),
    ("OTP: 5 min, 5 tries", False), ("Login rate limit → 429", False),
    ("Image magic-byte check, 2 MB", False),
]
text(s, 10.4, 2.4, 6.6, 4.8,
     [[("✓  ", {"color": RED, "bold": True}), (m, {"bold": b})] for m, b in meas], size=26, spacing=1.3)
box(s, 0.8, 7.5, 16.2, 1.5, fill=PINK)
box(s, 0.8, 7.5, 0.14, 1.5, fill=RED)
text(s, 1.2, 7.5, 15.6, 1.5, [[("System cleanup: ", {"bold": True, "color": RED}),
                               ("cron 03:00 UTC deletes expired OTP codes and refresh tokens", {})]],
     size=28, anchor=MSO_ANCHOR.MIDDLE)

# ---------------------------------------------------------------- 7 LIVE DEMO (divider)
s = new_slide("", 7, dark=True, notes=(
    "[~5 min | all] No slides now. Keep this slide only as a cue, then switch to the browser at "
    "https://welo-frontend-production.up.railway.app/ . Data is prepared (demo profile). Screenshots/video backup ready.\n"
    "1 Quang: register new customer -> OTP email -> verify -> login.\n"
    "2 Nguyen: customer search + filters, add to cart; narrow window once; enter one wrong input (bad phone / short password) and show error.\n"
    "3 Kiet: claim voucher, checkout COD (stock drops, voucher used); log in as Staff -> confirm the order (staff-only page).\n"
    "4 Nguyen: log in as Admin -> create product, upload image (Supabase), edit, delete (trash + undo). Admin-only: /admin/users.\n"
    "5 Quang: show cleanup job log / expired OTP removed."))
text(s, 1.2, 0.8, 12, 2.6, "LIVE DEMO", size=110, bold=True, color=WHITE)
text(s, 1.2, 2.9, 14, 0.8, "No slides · switch to the browser", size=36, color=WHITE)
items = [
    ("Quang", "Register → OTP → login"),
    ("Nguyên", "Search + filter · wrong input"),
    ("Nguyên", "Narrow window (responsive)"),
    ("Kiệt", "Voucher → COD checkout"),
    ("Kiệt", "Staff: process the order"),
    ("Nguyên", "Admin: product CRUD + image"),
    ("Quang", "Admin-only users · cleanup"),
]
for i, (who, what) in enumerate(items):
    y = 4.2 + i * 0.72
    box(s, 1.2, y, 2.3, 0.6, fill=WHITE)
    text(s, 1.2, y, 2.3, 0.6, who, size=24, bold=True, color=RED, align=PP_ALIGN.CENTER, anchor=MSO_ANCHOR.MIDDLE)
    text(s, 3.8, y, 12, 0.6, what, size=28, color=WHITE, anchor=MSO_ANCHOR.MIDDLE)

# ---------------------------------------------------------------- 8 AI USAGE
s = new_slide("AI usage", 8, notes=(
    "[~15 s | Kiet] Short table. We read, tested and edited every AI suggestion ourselves. "
    "(EDIT THIS TABLE: replace [AI tool] and verify each row matches what you really did.)"))
rows = [
    ("AI tool", "Part / file", "AI did", "We checked / changed", "Member"),
    ("ChatGPT", "scripts/gen_seed.py", "Drafted seed data SQL", "Fixed prices, FK order", "Nguyên"),
    ("ChatGPT", "Security / CORS config", "Gave generic CORS setup", "Restricted to our own origin", "Quang"),
    ("[AI tool]", "OrderPlacementService", "Reviewed edge cases", "Wrote tests, kept logic", "Kiệt"),
    ("[AI tool]", "frontEnd/src/pages/shop", "Scaffolded UI", "Restyled, tested 3 widths", "Nguyên"),
    ("[AI tool]", "RefreshTokenService", "Suggested grace period", "Unit-tested rotation", "Quang"),
]
widths = [2.0, 3.9, 3.9, 4.4, 2.0]
gt = s.shapes.add_table(len(rows), 5, Inches(0.8), Inches(1.9), Inches(sum(widths)), Inches(0.9 * len(rows)))
tbl = gt.table
tblPr = gt._element.graphic.graphicData.tbl.tblPr
for a in ("bandRow", "firstRow"):
    tblPr.set(a, "0")
for ci, wd in enumerate(widths):
    tbl.columns[ci].width = Inches(wd)
for ri, row in enumerate(rows):
    tbl.rows[ri].height = Inches(0.95 if ri else 0.8)
    for ci, val in enumerate(row):
        c = tbl.cell(ri, ci)
        c.fill.solid()
        c.fill.fore_color.rgb = RED if ri == 0 else (LIGHT if ri % 2 else WHITE)
        c.vertical_anchor = MSO_ANCHOR.MIDDLE
        tf = c.text_frame
        tf.word_wrap = True
        p = tf.paragraphs[0]
        r = p.add_run()
        r.text = val
        r.font.size = Pt(24)
        r.font.name = FONT
        r.font.bold = ri == 0
        r.font.color.rgb = WHITE if ri == 0 else INK
text(s, 0.8, 8.5, 16.2, 0.6, "Every AI suggestion was read, tested and edited by the member who shipped it.",
     size=24, color=GREY)

# ---------------------------------------------------------------- 9 LEARNED
s = new_slide("What we learned", 9, notes=(
    "[~20 s | each member 1 sentence+1 sentence] Kiet, Quang, Nguyen: read the Learned line and the Differently line."))
learn = [
    ("KIỆT · BACKEND", "One conditional UPDATE beats read-then-write for stock.", "Write order state-machine tests first."),
    ("QUANG · SECURITY", "Rotating refresh tokens need a grace period.", "Set up the mail relay before deploying; SMTP was blocked."),
    ("NGUYÊN · FRONTEND", "Zod + react-hook-form share rules with the server.", "Plan changed from vanilla JS to React; design 375 px first."),
]
for i, (who, l, d) in enumerate(learn):
    x = 0.8 + i * 5.5
    box(s, x, 1.9, 5.2, 7.0, fill=LIGHT)
    box(s, x, 1.9, 5.2, 0.85, fill=RED)
    text(s, x, 1.9, 5.2, 0.85, who, size=26, bold=True, color=WHITE, align=PP_ALIGN.CENTER, anchor=MSO_ANCHOR.MIDDLE)
    text(s, x + 0.2, 2.95, 4.8, 0.5, "LEARNED", size=24, bold=True, color=RED)
    text(s, x + 0.2, 3.45, 4.8, 2.3, l, size=26)
    text(s, x + 0.2, 5.85, 4.8, 0.5, "DO DIFFERENTLY", size=24, bold=True, color=RED)
    text(s, x + 0.2, 6.35, 4.8, 2.4, d, size=26)

# ---------------------------------------------------------------- 10 RESULTS
s = new_slide("Results and limits", 10, notes=(
    "[~25 s | Quang] What works / what does not. Public URL and GitHub on the slide. Thank you, questions."))
box(s, 0.8, 1.8, 7.9, 5.2, fill=LIGHT)
box(s, 0.8, 1.8, 7.9, 0.8, fill=RED)
text(s, 0.8, 1.8, 7.9, 0.8, "WORKS", size=28, bold=True, color=WHITE, align=PP_ALIGN.CENTER, anchor=MSO_ANCHOR.MIDDLE)
text(s, 1.0, 2.7, 7.5, 4.3, [[("✓  ", {"color": RED, "bold": True}), (t, {})] for t in [
    "OTP register, JWT login, 3 roles", "CRUD + trash/undo, search, filters",
    "Supabase product images", "Voucher wallet + COD checkout", "Cleanup job, responsive UI"]],
     size=26, spacing=1.25)
box(s, 9.1, 1.8, 7.9, 5.2, fill=LIGHT)
box(s, 9.1, 1.8, 7.9, 0.8, fill=INK)
text(s, 9.1, 1.8, 7.9, 0.8, "NOT YET", size=28, bold=True, color=WHITE, align=PP_ALIGN.CENTER, anchor=MSO_ANCHOR.MIDDLE)
text(s, 9.3, 2.7, 7.5, 4.3, [[("✗  ", {"color": INK, "bold": True}), (t, {})] for t in [
    "Order-status emails", "AI outfit stylist (planned)", "3D try-on (Phase 2)", "VietQR payment, return UI"]],
     size=26, spacing=1.25)
box(s, 0.8, 7.35, 16.2, 1.75, fill=RED)
text(s, 1.1, 7.35, 15.6, 1.75, [
    [("Live: ", {"bold": True}), ("welo-frontend-production.up.railway.app", {})],
    [("Code: ", {"bold": True}), ("github.com/Zerzo15/webDevProject", {})],
    [("Thank you · Questions?", {"bold": True})]],
     size=28, color=WHITE, anchor=MSO_ANCHOR.MIDDLE, spacing=1.1)

prs.save("WELO_Demo_Presentation.pptx")
print("saved")
