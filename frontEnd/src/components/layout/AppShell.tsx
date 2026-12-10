import { useState } from 'react';
import { Link, Outlet } from 'react-router';
import { Menu, X, ShoppingBag, User } from 'lucide-react';

import { useAuth } from '../../auth/AuthContext';

type NavItem = { to: string; label: string };

/** Menu theo vai trò: khách và CUSTOMER mua hàng, STAFF và ADMIN quản trị. */
function navItemsFor(role: string | undefined): NavItem[] {
  const items: NavItem[] = [{ to: '/products', label: 'Sản phẩm' }];
  if (role === 'CUSTOMER') {
    items.push({ to: '/vouchers', label: 'Voucher' }, { to: '/orders', label: 'Đơn hàng' });
  }
  if (role === 'ADMIN') items.push({ to: '/admin/categories', label: 'Quản trị' });
  if (role === 'STAFF') items.push({ to: '/staff/orders', label: 'Xử lý đơn' });
  return items;
}

export function AppShell() {
  const [drawerOpen, setDrawerOpen] = useState(false);
  const { user } = useAuth();
  const navItems = navItemsFor(user?.role);
  const canShop = !user || user.role === 'CUSTOMER';

  return (
    <div className="min-h-screen flex flex-col bg-white text-neutral-900">
      <div className="bg-neutral-900 text-white text-center py-2 text-xs">
        WELO LifeWear · Miễn phí giao hàng cho đơn từ 500.000đ
      </div>

      <header className="sticky top-0 z-30 bg-white border-b border-neutral-200">
        <div className="max-w-7xl mx-auto px-4 h-16 flex items-center justify-between gap-4">
          {/* Mobile Hamburger (< 768px) */}
          <button
            onClick={() => setDrawerOpen(true)}
            aria-label="Mở menu"
            className="md:hidden min-w-[44px] min-h-[44px] grid place-items-center"
          >
            <Menu className="w-6 h-6" />
          </button>

          {/* WELO Logo */}
          <Link to="/" className="bg-[#e60012] text-white font-bold text-xs leading-none w-11 h-11 grid place-items-center tracking-wider shrink-0">
            WE<br />LO
          </Link>

          {/* Desktop Nav */}
          <nav className="hidden md:flex items-center gap-6 flex-1 ml-6 font-semibold text-sm">
            {navItems.map((item) => (
              <Link key={item.to} to={item.to} className="py-5 hover:text-[#e60012]">{item.label}</Link>
            ))}
          </nav>

          {/* Right Icons (>= 44px touch targets) */}
          <div className="flex items-center gap-1">
            <Link to={user ? '/profile' : '/login'} aria-label="Tài khoản" className="min-w-[44px] min-h-[44px] grid place-items-center hover:bg-neutral-100">
              <User className="w-5 h-5" />
            </Link>
            {canShop && (
              <Link to="/cart" aria-label="Giỏ hàng" className="min-w-[44px] min-h-[44px] grid place-items-center hover:bg-neutral-100 relative">
                <ShoppingBag className="w-5 h-5" />
              </Link>
            )}
          </div>
        </div>
      </header>

      {/* Mobile Drawer */}
      {drawerOpen && (
        <div className="fixed inset-0 z-50 md:hidden flex">
          <div className="fixed inset-0 bg-black/40" onClick={() => setDrawerOpen(false)} />
          <div className="relative bg-white w-72 max-w-[80vw] h-full p-5 flex flex-col gap-2 z-10">
            <div className="flex items-center justify-between pb-4 border-b border-neutral-200">
              <span className="font-bold text-lg">WELO</span>
              <button onClick={() => setDrawerOpen(false)} aria-label="Đóng menu" className="min-w-[44px] min-h-[44px] grid place-items-center">
                <X className="w-6 h-6" />
              </button>
            </div>
            <Link to="/" onClick={() => setDrawerOpen(false)} className="min-h-[44px] flex items-center font-medium">Trang chủ</Link>
            {navItems.map((item) => (
              <Link key={item.to} to={item.to} onClick={() => setDrawerOpen(false)} className="min-h-[44px] flex items-center font-medium">{item.label}</Link>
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