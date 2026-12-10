import { Link, Outlet, useLocation } from 'react-router-dom';

const NAV_ITEMS = [
  { to: '/staff/orders', label: 'Đơn hàng' },
  { to: '/staff/inventory', label: 'Tồn kho' },
];

/** Khu làm việc của nhân viên: chỉ xử lý đơn và tồn kho. Admin cũng vào được. */
export function StaffLayout() {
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
