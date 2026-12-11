# QA report — D2-9 responsive pass

Date: 2026-12-11
Build: `feature/d2-9-responsive-qa` (from `main` `ebe6fd1`)
Widths: **1920×1080**, **768×1024**, **375×667**
Tool: `scripts/qa_screenshots.mjs` (headless Chromium, Chrome DevTools Protocol)
Images: `docs/qa/<screen>-<width>.png` (45 files)

## Method

1. Start the backend on `:8080` and Vite on `:5174`.
2. Start the browser with remote debugging, then run `node scripts/qa_screenshots.mjs`.
3. The script clears cookies, shoots the 7 public screens, logs in as a customer (cart has one item), shoots the 4 customer screens, logs in as an admin, then shoots the 4 admin screens.

Local QA accounts used for the shots: `qa.customer@welo.local` (CUSTOMER), `qa.admin@welo.local` (ADMIN). These are local test rows, not demo data.

## Screens covered

| Screen | Path | 1920 | 768 | 375 |
| --- | --- | :--: | :--: | :--: |
| Home | `/` | pass | pass | pass |
| Product list | `/products` | pass | pass | pass |
| Product detail | `/products/51` | pass | pass | pass |
| Login | `/login` | pass | pass | pass |
| Register | `/register` | pass | pass | pass |
| Verify OTP | `/verify-otp` | pass | pass | pass |
| Not found | unknown path | pass (fixed) | pass | pass |
| Cart | `/cart` | pass | pass | pass |
| Checkout | `/checkout` | pass | pass | pass |
| Vouchers | `/vouchers` | pass | pass | pass |
| Profile | `/profile` | pass | pass | pass |
| Admin categories | `/admin/categories` | pass | pass | pass |
| Admin products | `/admin/products` | pass | pass | pass |
| Admin users | `/admin/users` | pass | pass | pass |
| Admin vouchers | `/admin/vouchers` | pass | pass | pass |

Checked on every screen: no page-level horizontal scroll, hamburger under 768 px, touch targets of at least 44 px, loading skeleton, empty state, confirm dialog and inline field errors.

## Fixes in this branch

| # | Finding | Fix |
| --- | --- | --- |
| 1 | The header showed **Quản trị** to visitors and customers. | `AppShell` shows the link only for ADMIN and STAFF, in the top bar and in the mobile drawer. |
| 2 | The account icon always opened `/login`, even when signed in. | The icon opens `/profile` when a user is signed in, `/login` when not. |
| 3 | The 404 page had English text and no header or footer. | Vietnamese text; the route now sits inside `AppShell`. |

`npm run build` and `npm run lint` pass. Lint keeps one old warning in `admin/ProductsPage.tsx` (`react-hook-form` `watch`).

## Open items (not fixed here)

| # | Finding | Owner |
| --- | --- | --- |
| 1 | The cart line shows the unit price twice (under the name and on the right). | Dev 3 (`CartPage.tsx`) |
| 2 | `/vouchers` is empty on the local DB: there are no active vouchers to claim. | Dev 3 (voucher seed) |
| 3 | The header cart icon has no item count (D2-8 asks for one). | Dev 2, needs the cart query in `AppShell` |
| 4 | The admin sub-menu at 375 px scrolls sideways and cuts the last item until you scroll. It works, but a hint would help. | Dev 2 (nice to have) |
| 5 | Product images are flat colour placeholders until `scripts/gen_seed.py` writes real files to `uploads/`. | Dev 2 (seed) |
