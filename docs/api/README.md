# WELO API documents

| File | What it holds |
| --- | --- |
| `openapi.yaml` | The API contract: 54 paths, schemas, status codes, security. Keep it in step with the controllers. |
| `welo-postman-collection.json` | Postman v2.1 collection: 15 folders, 77 requests. |
| `welo-postman-environment.json` | Postman environment with `baseUrl` and the ids that the requests need. |

## Use the collection

1. In Postman, choose **Import** and add the collection and the environment.
2. Pick the **WELO - Local** environment. It points `baseUrl` to `http://localhost:8080`.
3. Set `demoPassword` to the password of your demo accounts. The value is a secret, so it is empty in git.
4. Run a **Login** request first (`02. Auth & Profile` → `Login (CUSTOMER)`). Its test script fills `accessToken` and `xsrfToken`.
5. Send the other requests in the same folder. Requests that change data need `X-XSRF-TOKEN: {{xsrfToken}}`.

For the deployed site, copy the environment and set `baseUrl` to the public URL.

`voucherId` is the id of a voucher in the customer's wallet, not the voucher code. Checkout Preview and Place Order use it. Set it to a voucher the customer has claimed, or set it to `null` to order without a voucher.

## Payments & SePay

Folder **15. Payments & SePay** covers VietQR bank transfers (`GET /api/checkout/payment-methods`, `GET /api/orders/{id}/payment`, `POST /api/admin/orders/{id}/confirm-payment`) and the SePay Payment Gateway (`POST /api/orders/{id}/sepay-checkout`, `POST /api/payments/sepay-ipn`, `POST /api/payments/sepay-webhook`).

- `POST /api/orders/{id}/sepay-checkout` returns `{ action, fields }` (an HMAC-SHA256 signed form); the frontend submits an HTML `<form method="POST">` to `action`, and SePay redirects back to `/orders/{id}?payment=success|error|cancel`.
- `POST /api/payments/sepay-ipn` and `POST /api/payments/sepay-webhook` are public and CSRF-exempt; authenticate them with `X-Secret-Key` (matching `PAYMENT_SEPAY_IPN_SECRET` or `PAYMENT_SEPAY_SECRET_KEY`) or `Authorization: Apikey <PAYMENT_SEPAY_API_KEY>` respectively.

## Role examples

Folder **14. Role checks (expected 401/403)** holds one request per guard. Login as the named role first, then send the request. Each request has a test that asserts the status. Results against the local API on 2026-12-11:

| Call | Role | Status |
| --- | --- | --- |
| `GET /api/cart` | no token | 401 |
| `GET /api/cart` | CUSTOMER | 200 |
| `GET /api/cart` | ADMIN | 403 |
| `GET /api/admin/users` | CUSTOMER | 403 |
| `GET /api/admin/users` | STAFF | 403 |
| `GET /api/admin/users` | ADMIN | 200 |
| `GET /api/admin/orders` | CUSTOMER | 403 |
| `GET /api/admin/orders` | STAFF | 200 |

## Demo accounts

The `demo` profile makes these accounts from `app.demo.seed-password`. The email names are in the environment file. Contact the dev for demo accounts password.

| Role | Email |
| --- | --- |
| ADMIN | `admin@welo.vn` |
| STAFF | `staff@welo.vn` |
| CUSTOMER | `customer@welo.vn` |

## Check that the contract matches the code

Run this from the repo root. It lists any controller route that `openapi.yaml` does not document.

```bash
python3 - <<'PY'
import re, glob
raw = open('docs/api/openapi.yaml', encoding='utf-8').read()
block = raw[raw.find('\npaths:'):raw.find('\ncomponents:')]
spec = {re.sub(r'\{[^}]+\}', '{}', p) for p in re.findall(r'^  (/[^\s:]+):', block, re.M)}
code = set()
for f in glob.glob('backend/webApplication/src/main/java/**/Controller/*.java', recursive=True):
    src = open(f, encoding='utf-8').read()
    base = re.findall(r'@RequestMapping\(\s*(?:value\s*=\s*)?"([^"]+)"', src)
    prefix = base[0] if base else ''
    for m in ['Get', 'Post', 'Put', 'Patch', 'Delete']:
        for p in re.findall(r'@' + m + r'Mapping\(\s*(?:value\s*=\s*)?"([^"]*)"', src):
            code.add(re.sub(r'\{[^}]+\}', '{}', (prefix.rstrip('/') + '/' + p.lstrip('/')).rstrip('/') or '/'))
print('missing from openapi:', sorted(code - spec) or 'none')
PY
```
