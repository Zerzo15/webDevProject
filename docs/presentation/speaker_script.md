# WELO: Speaker Script (10 minutes)

Speakers: **Kiệt** = Backend · **Quang** = Security · **Nguyên** = Frontend
Plan: ~4 min slides · ~5 min live demo · ~1 min close. Practise once with a timer; the teacher stops at 10:00.

| Time | Slide | Speaker |
|---|---|---|
| 0:00–0:20 | 1 Title | Kiệt |
| 0:20–0:55 | 2 Problem and users | Nguyên |
| 0:55–1:45 | 3 Architecture | Nguyên + Kiệt |
| 1:45–2:20 | 4 Database | Kiệt |
| 2:20–3:20 | 5 Technical highlight | Kiệt |
| 3:20–4:00 | 6 Security + cleanup | Quang |
| 4:00–9:00 | 7 Live demo | All |
| 9:00–9:20 | 8 AI usage | Kiệt |
| 9:20–9:40 | 9 What we learned | Each, 1 line |
| 9:40–10:00 | 10 Results + close | Quang |

---

## Slide 1: Title (Kiệt, 20 s)
"Good morning. We are Team 03 from International University, and this is **WELO**, our web application project: an e-commerce website with automatic styling based on personal context, a fashion store inspired by UNIQLO's clean red-and-white style. I'm Kiệt and I built the backend: cart, checkout, orders and vouchers. Quang built security, meaning OTP, login, roles and the cleanup job. Nguyên built the frontend, meaning the storefront, the admin UI and image upload. We each speak, and we each demo our own part."

## Slide 2: Problem and users (Nguyên, 35 s)
"The problem in one sentence: a small fashion shop needs a simple online store with live stock, safe checkout and tools for its staff.
We have three roles. **Customers** browse, search, claim vouchers and check out with cash on delivery. **Staff** process orders and adjust stock, but they can't manage users. **Admins** do everything staff do, plus manage users, products, categories and vouchers. Guests can only browse."

## Slide 3: Architecture (Nguyên 25 s, then Kiệt 25 s)
**Nguyên:** "The browser runs a React and TypeScript single-page app. We chose React for reusable components, Vite for fast builds and Tailwind for quick, consistent styling. Nginx serves it and proxies `/api`, so cookies and CSRF tokens stay same-origin."
**Kiệt:** "The server is Spring Boot 4 on Java 21. We chose it for built-in security, JPA and scheduling. The database is MySQL 8, and Flyway versions every schema change. Product images go to Supabase Storage. OTP emails go through a Google Apps Script relay, because Railway blocks SMTP ports. Everything is deployed with Docker on Railway."

## Slide 4: Database (Kiệt, 35 s)
"We have 17 tables. Here are the main ones. Categories contain products, and products have variants with size, color and stock. Users place orders, and orders contain order items that point to variants. Vouchers are claimed into a user wallet and used on orders. Three junction tables handle many-to-many links: `cart_items`, `order_items` and `product_tags`. One design choice: `order_items.unit_price` is a snapshot, so old orders never change when prices change. Core tables also use soft delete."

## Slide 5: Technical highlight (Kiệt, 60 s)
"The hardest problem was overselling. Two customers buy the last shirt at the same moment. If we read the stock and then write it, both succeed.
Our fix is this one `UPDATE`. It checks `stock >= qty` and subtracts in the same statement, and the database locks the row. If zero rows change, the stock wasn't enough, and we throw `InsufficientStockException`.
The whole checkout is one `@Transactional` method: price re-check, stock, voucher, order, items and status history. If anything fails, everything rolls back, so we never lose stock or burn a voucher on a failed order."

## Slide 6: Security + cleanup (Quang, 40 s)
"The security measures I built: passwords are hashed with **BCrypt cost 12**, and every admin endpoint has an `@PreAuthorize` role check on the server, so hiding a button in the UI is never our only protection. We also use JWT with a rotating HttpOnly refresh cookie, CSRF tokens, a login rate limit that returns 429, and image checks by file signature.
OTP codes expire after 5 minutes and allow 5 tries. Expired codes and tokens pile up, so this scheduled job runs at 03:00 UTC and deletes them. That's our system cleanup feature."

## Slide 7: Live demo (about 5 min, no slides)
Switch to the browser: https://welo-frontend-production.up.railway.app/
Data is prepared. Screenshots or a video are ready as a backup.

| Min | Who | Do and say |
|---|---|---|
| 0:00 | Quang | Register a new customer. Show the OTP email, enter the code and log in. Then enter a wrong OTP once and show the error. *"Code expires in 5 min, 5 tries max."* |
| 1:00 | Nguyên | Customer view: search, and filter by category and price. Narrow the browser window once to show the mobile menu and layout. *"Responsive at 375, 768 and 1920 px."* |
| 2:00 | Kiệt | Add to cart, claim a voucher, and check out with COD. Point out the total, the voucher applied and the stock drop. Enter a bad phone number once and show the error. |
| 3:00 | Kiệt | Log in as **Staff** (`staff@welo.vn`). Confirm the order, which is a staff-only action. *"Status history is recorded."* |
| 3:45 | Nguyên | Log in as **Admin** (`admin@welo.vn`). Product workflow: **create** a product, **upload an image** (it goes to Supabase), **edit** it, then **delete** it and show trash and undo. |
| 4:30 | Quang | Admin-only page `/admin/users`: filter users and change a role. Show the cleanup job log line or an expired OTP being removed. |

Roles to show: Customer (cart), Staff (confirm orders), Admin (users). The password is the `APP_DEMO_SEED_PASSWORD` value.

## Slide 8: AI usage (Kiệt, 20 s)
"We used AI for a few tasks, listed here. For every one, the member who shipped it read, tested and edited the result. For example, we unit-tested the token rotation ourselves and checked the API spec against the real controllers."
*(Adjust this to match your real table.)*

## Slide 9: What we learned (10 s each)
- **Kiệt:** "I learned that one conditional `UPDATE` beats read-then-write for stock. Next time I'd write the order state-machine tests first."
- **Quang:** "I learned that rotating refresh tokens need a grace period. Next time I'd set up the mail relay before deploying, because SMTP was blocked."
- **Nguyên:** "I learned that Zod and react-hook-form let us share validation rules with the server. Next time I'd design the 375 px phone layout first."

## Slide 10: Results and close (Quang, 20 s)
"What works: OTP registration, JWT login, three roles, full CRUD with trash and undo, search and filters, Supabase images, the voucher wallet, COD checkout, the cleanup job and the responsive UI. Not yet done: the AI outfit stylist we proposed at the start (the body-profile table is ready), the 3D try-on planned as Phase 2, order-status emails, VietQR payment and the return UI. The live site and our GitHub link are on screen. Thank you. We're happy to take questions."

---

## Backup plan
- If the internet fails, show screenshots in `screenshots/` and `docs/qa/`, or a short pre-recorded video.
- If the OTP email is slow, use a pre-verified account and show the OTP step with screenshots.
- Rule: if you're behind at 8:30, skip the Quang `/admin/users` step and go straight to slide 8.
