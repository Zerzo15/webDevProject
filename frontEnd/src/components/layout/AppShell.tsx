import { useEffect, useState } from 'react';
import { Link, NavLink, Outlet, useLocation, useNavigationType } from 'react-router';
import { Menu, Search, ShoppingBag, X } from 'lucide-react';

import { getShippingPolicy } from '../../api/storefront';

import { useAuth } from '../../auth/AuthContext';
import { AccountMenu } from './AccountMenu';
import { HeaderSearch } from './HeaderSearch';
import { useCartCount } from './useCartCount';
import { WeloLogo } from './WeloLogo';

type NavItem = { to: string; label: string };

/** Menu theo vai trò: khách chỉ thấy Sản phẩm; customer thấy thêm Voucher; staff và admin thấy thêm lối vào khu làm việc. */
function navItemsFor(role: string | undefined): NavItem[] {
  const items: NavItem[] = [{ to: '/products', label: 'Sản phẩm' }];
  if (role === 'CUSTOMER') items.push({ to: '/vouchers', label: 'Voucher' });
  if (role === 'STAFF') items.push({ to: '/staff/orders', label: 'Xử lý đơn' });
  if (role === 'ADMIN') {
    items.push({ to: '/admin/products', label: 'Quản trị' });
    items.push({ to: '/admin/vouchers', label: 'Voucher' });
  }
  return items;
}

export function AppShell() {
  const { user } = useAuth();
  const location = useLocation();
  const navigationType = useNavigationType();
  const [drawerOpen, setDrawerOpen] = useState(false);
  const [searchOpen, setSearchOpen] = useState(false);
  const [freeThreshold, setFreeThreshold] = useState<number>(500000);

  useEffect(() => {
    void getShippingPolicy().then((policy) => setFreeThreshold(policy.freeThreshold));
  }, []);

  useEffect(() => {
    if (navigationType !== 'POP') {
      window.scrollTo(0, 0);
    }
  }, [location.pathname, navigationType]);

  const role = user?.role;
  const showCart = role === undefined || role === 'CUSTOMER';
  const cartCount = useCartCount(role === 'CUSTOMER');
  const navItems = navItemsFor(role);

  return (
    <div className="min-h-screen flex flex-col bg-white text-neutral-900">
      <div className="bg-neutral-900 text-white text-center py-2 text-xs">
        {freeThreshold > 0
          ? `WELO LifeWear · Miễn phí giao hàng cho đơn từ ${freeThreshold.toLocaleString('vi-VN')}đ`
          : 'WELO LifeWear · Thời trang tối giản cho mỗi ngày'}
      </div>

      <header className="sticky top-0 z-30 bg-white border-b border-neutral-200">
        <div className="max-w-7xl mx-auto px-4 h-[68px] flex items-center gap-3">
          <button
            onClick={() => setDrawerOpen(true)}
            aria-label="Mở menu"
            className="md:hidden min-w-[44px] min-h-[44px] grid place-items-center"
          >
            <Menu className="w-6 h-6" />
          </button>

          <WeloLogo />

          <nav className="hidden md:flex items-center gap-6 font-medium text-sm whitespace-nowrap">
            {navItems.map((item) => (
              <NavLink
                key={item.to}
                to={item.to}
                className={({ isActive }) => `py-5 hover:text-[#e60012] ${isActive ? 'text-[#e60012]' : ''}`}
              >
                {item.label}
              </NavLink>
            ))}
          </nav>

          <HeaderSearch className="hidden md:flex ml-auto min-w-[160px] max-w-[520px] flex-1" />

          <div className="ml-auto md:ml-0 flex items-center gap-1">
            <button
              type="button"
              onClick={() => setSearchOpen((value) => !value)}
              aria-label="Tìm kiếm"
              aria-expanded={searchOpen}
              className="md:hidden min-w-[44px] min-h-[44px] grid place-items-center rounded-full hover:bg-neutral-100"
            >
              <Search className="w-5 h-5" />
            </button>
            <AccountMenu />
            {showCart && (
              <Link
                to="/cart"
                aria-label={cartCount > 0 ? `Giỏ hàng, ${cartCount} sản phẩm` : 'Giỏ hàng'}
                className="relative min-w-[44px] min-h-[44px] grid place-items-center rounded-full hover:bg-neutral-100"
              >
                <ShoppingBag className="w-5 h-5" />
                {cartCount > 0 && (
                  <span className="absolute right-0.5 top-1 grid h-[17px] min-w-[17px] place-items-center rounded-full bg-[#e60012] px-1 text-[11px] font-medium text-white">
                    {cartCount > 99 ? '99+' : cartCount}
                  </span>
                )}
              </Link>
            )}
          </div>
        </div>

        {searchOpen && (
          <div className="md:hidden border-t border-neutral-200 px-4 py-2">
            <HeaderSearch autoFocus onDone={() => setSearchOpen(false)} />
          </div>
        )}
      </header>

      {drawerOpen && (
        <div className="fixed inset-0 z-50 md:hidden flex">
          <div className="fixed inset-0 bg-black/40" onClick={() => setDrawerOpen(false)} />
          <div className="relative bg-white w-72 max-w-[80vw] h-full p-5 flex flex-col gap-2 z-10">
            <div className="flex items-center justify-between pb-4 border-b border-neutral-200">
              <WeloLogo compact onClick={() => setDrawerOpen(false)} />
              <button onClick={() => setDrawerOpen(false)} aria-label="Đóng menu" className="min-w-[44px] min-h-[44px] grid place-items-center">
                <X className="w-6 h-6" />
              </button>
            </div>
            <Link to="/" onClick={() => setDrawerOpen(false)} className="min-h-[44px] flex items-center font-medium">Trang chủ</Link>
            {navItems.map((item) => (
              <Link key={item.to} to={item.to} onClick={() => setDrawerOpen(false)} className="min-h-[44px] flex items-center font-medium">
                {item.label}
              </Link>
            ))}
          </div>
        </div>
      )}

      <main className="flex-1">
        <Outlet />
      </main>

      <footer className="border-t border-neutral-200 py-8 text-center text-xs text-neutral-500">
        © 2026 WELO Storefront
      </footer>
    </div>
  );
}
