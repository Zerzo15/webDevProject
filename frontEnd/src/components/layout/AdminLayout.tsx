import { Link, Outlet, useLocation } from 'react-router-dom';

/** Khu quản trị: chỉ Admin. Đơn hàng và tồn kho nằm ở khu /staff (Admin cũng dùng được). */
const NAV_ITEMS = [
  { to: '/admin/categories', label: 'Danh mục' },
  { to: '/admin/products', label: 'Sản phẩm' },
  { to: '/staff/orders', label: 'Đơn hàng' },
  { to: '/staff/inventory', label: 'Tồn kho' },
  { to: '/admin/vouchers', label: 'Voucher' },
  { to: '/admin/users', label: 'Người dùng' },
];

export function AdminLayout() {
  const { pathname } = useLocation();
  return (
    <div className="max-w-7xl mx-auto px-4 py-6 flex flex-col md:flex-row gap-6">
      <aside className="w-full md:w-56 shrink-0 flex md:flex-col gap-1 overflow-x-auto border-b md:border-b-0 md:border-r border-neutral-200 pb-3 md:pb-0 md:pr-4">
        {NAV_ITEMS.map((item) => (
          <Link
            key={item.to}
            to={item.to}
            className={`px-3 min-h-[44px] flex items-center text-sm font-medium whitespace-nowrap ${
              pathname.startsWith(item.to) ? 'bg-neutral-900 text-white' : 'text-neutral-700 hover:bg-neutral-100'
            }`}
          >
            {item.label}
          </Link>
        ))}
      </aside>
      <div className="flex-1 min-w-0">
        <Outlet />
      </div>
    </div>
  );
}
