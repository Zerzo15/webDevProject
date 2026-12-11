#!/usr/bin/env node
// Capture every WELO screen at the three QA widths (1920x1080, 768x1024, 375x667).
//
// Usage:
//   1. Start backend (:8080) and frontend (:5174).
//   2. Start a Chromium browser with remote debugging, for example:
//        "/Applications/Opera.app/Contents/MacOS/Opera" --headless=new \
//          --user-data-dir=/tmp/welo-qa-profile --remote-debugging-port=9222 about:blank
//   3. node scripts/qa_screenshots.mjs
//
// Output: docs/qa/<screen>-<width>.png
//
// Accounts: the script logs in with an existing CUSTOMER and ADMIN account.
// Pass QA_CUSTOMER_EMAIL / QA_CUSTOMER_PASSWORD / QA_ADMIN_EMAIL / QA_ADMIN_PASSWORD
// to override the local QA accounts.

const CDP_PORT = process.env.CDP_PORT || '9222';
const BASE = process.env.QA_BASE_URL || 'http://localhost:5174';
const OUT_DIR = process.env.QA_OUT_DIR || 'docs/qa';
const CUSTOMER = {
  email: process.env.QA_CUSTOMER_EMAIL || 'qa.customer@welo.local',
  password: process.env.QA_CUSTOMER_PASSWORD || 'TestPass123!',
};
const ADMIN = {
  email: process.env.QA_ADMIN_EMAIL || 'qa.admin@welo.local',
  password: process.env.QA_ADMIN_PASSWORD || 'QaPass123!',
};

const WIDTHS = [
  { name: '1920', width: 1920, height: 1080, mobile: false },
  { name: '768', width: 768, height: 1024, mobile: true },
  { name: '375', width: 375, height: 667, mobile: true },
];

// Screens captured after the visitor is logged out.
const PUBLIC_SCREENS = [
  { name: 'home', path: '/' },
  { name: 'products', path: '/products' },
  { name: 'product-detail', path: '/products/51' },
  { name: 'login', path: '/login' },
  { name: 'register', path: '/register' },
  { name: 'verify-otp', path: '/verify-otp' },
  { name: 'not-found', path: '/khong-ton-tai' },
];

const CUSTOMER_SCREENS = [
  { name: 'cart', path: '/cart' },
  { name: 'checkout', path: '/checkout' },
  { name: 'vouchers', path: '/vouchers' },
  { name: 'profile', path: '/profile' },
];

const ADMIN_SCREENS = [
  { name: 'admin-categories', path: '/admin/categories' },
  { name: 'admin-products', path: '/admin/products' },
  { name: 'admin-users', path: '/admin/users' },
  { name: 'admin-vouchers', path: '/admin/vouchers' },
];

const sleep = (ms) => new Promise((resolve) => setTimeout(resolve, ms));

async function connect() {
  const targets = await (await fetch(`http://127.0.0.1:${CDP_PORT}/json`)).json();
  const page = targets.find((t) => t.type === 'page');
  if (!page) throw new Error('No page target. Start Chromium with --remote-debugging-port.');

  const ws = new WebSocket(page.webSocketDebuggerUrl);
  await new Promise((resolve, reject) => {
    ws.addEventListener('open', resolve, { once: true });
    ws.addEventListener('error', reject, { once: true });
  });

  let nextId = 1;
  const pending = new Map();
  ws.addEventListener('message', (event) => {
    const msg = JSON.parse(event.data);
    if (msg.id && pending.has(msg.id)) {
      const { resolve, reject } = pending.get(msg.id);
      pending.delete(msg.id);
      if (msg.error) reject(new Error(`${msg.error.message} (${msg.error.code})`));
      else resolve(msg.result);
    }
  });

  const send = (method, params = {}) =>
    new Promise((resolve, reject) => {
      const id = nextId++;
      pending.set(id, { resolve, reject });
      ws.send(JSON.stringify({ id, method, params }));
    });

  await send('Page.enable');
  await send('Runtime.enable');
  await send('Network.enable');
  return { send, close: () => ws.close() };
}

async function evaluate(send, expression) {
  const result = await send('Runtime.evaluate', {
    expression,
    awaitPromise: true,
    returnByValue: true,
  });
  if (result.exceptionDetails) {
    throw new Error(result.exceptionDetails.exception?.description || 'Page evaluation failed');
  }
  return result.result.value;
}

async function goto(send, viewport, path) {
  await send('Emulation.setDeviceMetricsOverride', {
    width: viewport.width,
    height: viewport.height,
    deviceScaleFactor: 1,
    mobile: viewport.mobile,
  });
  await send('Page.navigate', { url: `${BASE}${path}` });
  // Wait for the document, then give React Query and the API a moment to paint.
  for (let i = 0; i < 60; i += 1) {
    const state = await evaluate(send, 'document.readyState');
    if (state === 'complete') break;
    await sleep(100);
  }
  for (let i = 0; i < 40; i += 1) {
    const textLength = await evaluate(send, 'document.body ? document.body.innerText.trim().length : 0');
    if (textLength > 40) break;
    await sleep(150);
  }
  await sleep(1200);
}

async function shot(send, file) {
  const { data } = await send('Page.captureScreenshot', { format: 'png', fromSurface: true });
  const { writeFile, mkdir } = await import('node:fs/promises');
  await mkdir(OUT_DIR, { recursive: true });
  await writeFile(file, Buffer.from(data, 'base64'));
}

async function login(send, viewport, account) {
  await goto(send, viewport, '/login');
  const body = JSON.stringify({ loginId: account.email, password: account.password });
  const status = await evaluate(
    send,
    `fetch('/api/user/login', { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: ${JSON.stringify(body)} })
       .then((r) => r.status)`,
  );
  if (status !== 200) throw new Error(`Login failed for ${account.email}: HTTP ${status}`);
}

// Clearing the refresh cookie is the only reliable logout for headless runs:
// a bare fetch() cannot send the CSRF header that POST /api/user/logout needs.
async function logout(send) {
  await send('Network.clearBrowserCookies');
}

async function addOneCartItem(send, viewport, account) {
  await goto(send, viewport, '/products');
  const body = JSON.stringify({ loginId: account.email, password: account.password });
  const result = await evaluate(
    send,
    `(async () => {
       const login = await fetch('/api/user/login', { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: ${JSON.stringify(body)} });
       const token = (await login.json()).accessToken;
       const auth = { Authorization: 'Bearer ' + token, 'Content-Type': 'application/json' };
       const list = await fetch('/api/products?page=0&size=10').then((r) => r.json());
       const csrfCookie = document.cookie.split('; ').find((c) => c.startsWith('XSRF-TOKEN='));
       const csrf = csrfCookie ? decodeURIComponent(csrfCookie.split('=')[1]) : '';
       const variant = list.content.flatMap((p) => p.variants || []).find((v) => v.stockQuantity > 0);
       if (!variant) return 'no variant';
       const cart = await fetch('/api/cart', { headers: auth }).then((r) => (r.ok ? r.json() : { items: [] }));
       const already = (cart.items || []).some((i) => i.variantId === variant.id);
       if (already) return 'already';
       const res = await fetch('/api/cart/items', {
         method: 'POST',
         headers: { ...auth, 'X-XSRF-TOKEN': csrf },
         body: JSON.stringify({ variantId: variant.id, quantity: 1 }),
       });
       return res.status;
     })()`,
  );
  console.log(`cart seed: ${result}`);
}

async function captureAll(send, screens) {
  for (const viewport of WIDTHS) {
    for (const screen of screens) {
      await goto(send, viewport, screen.path);
      await shot(send, `${OUT_DIR}/${screen.name}-${viewport.name}.png`);
      console.log(`saved ${screen.name}-${viewport.name}.png`);
    }
  }
}

async function main() {
  const { send, close } = await connect();
  try {
    const desktop = WIDTHS[0];
    await logout(send);
    await captureAll(send, PUBLIC_SCREENS);

    await login(send, desktop, CUSTOMER);
    await addOneCartItem(send, desktop, CUSTOMER);
    await captureAll(send, CUSTOMER_SCREENS);

    await logout(send);
    await login(send, desktop, ADMIN);
    await captureAll(send, ADMIN_SCREENS);
  } finally {
    close();
  }
}

main().catch((error) => {
  console.error(error.message);
  process.exit(1);
});
