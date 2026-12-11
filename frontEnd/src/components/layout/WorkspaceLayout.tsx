import { NavLink, Outlet } from 'react-router';

import { useAuth, type UserRole } from '../../auth/AuthContext';

type Item = { to: string; label: string; roles: UserRole[] };
type Group = { title: string; items: Item[] };

const BOTH: UserRole[] = ['ADMIN', 'STAFF'];
const ADMIN_ONLY: UserRole[] = ['ADMIN'];

/** Mục nào thấy được là do vai trò: Staff chỉ có đơn hàng và tồn kho, Admin thấy tất cả. */
const GROUPS: Group[] = [
  {
    title: 'Bán hàng',
    items: [
      { to: '/staff/orders', label: 'Đơn hàng', roles: BOTH },
      { to: '/staff/inventory', label: 'Tồn kho', roles: BOTH },
    ],
  },
  {
    title: 'Cửa hàng',
    items: [
      { to: '/admin/products', label: 'Sản phẩm', roles: ADMIN_ONLY },
      { to: '/admin/categories', label: 'Danh mục', roles: ADMIN_ONLY },
    ],
  },
  { title: 'Khuyến mãi', items: [{ to: '/admin/vouchers', label: 'Voucher', roles: ADMIN_ONLY }] },
  { title: 'Hệ thống', items: [{ to: '/admin/users', label: 'Người dùng', roles: ADMIN_ONLY }] },
];

const linkClass = ({ isActive }: { isActive: boolean }) =>
  `flex min-h-[44px] items-center whitespace-nowrap rounded-md px-3 text-sm ${
    isActive ? 'bg-neutral-900 font-medium text-white' : 'text-neutral-700 hover:bg-neutral-100'
  }`;

/** Khung làm việc chung của Staff và Admin; chỉ khác menu theo vai trò. */
export function WorkspaceLayout() {
  const { user } = useAuth();
  const role = user?.role;

  const groups = GROUPS.map((group) => ({
    ...group,
    items: group.items.filter((item) => role && item.roles.includes(role)),
  })).filter((group) => group.items.length > 0);

  return (
    <div className="mx-auto flex max-w-7xl flex-col gap-4 px-4 py-6 md:flex-row md:gap-6">
      <nav
        aria-label={role === 'ADMIN' ? 'Quản trị' : 'Nhân viên'}
        className="shrink-0 border-b border-neutral-200 pb-3 md:w-56 md:border-b-0 md:border-r md:pb-0 md:pr-4"
      >
        <p className="mb-2 hidden px-3 text-xs font-medium text-neutral-500 md:block">
          {role === 'ADMIN' ? 'Quản trị viên' : 'Nhân viên'}
        </p>
        {/* Điện thoại: một hàng cuộn ngang. Máy tính: cột có tiêu đề nhóm. */}
        <div className="flex gap-1 overflow-x-auto md:flex-col md:gap-0 md:overflow-visible">
          {groups.map((group) => (
            <div key={group.title} className="flex gap-1 md:mb-3 md:flex-col">
              <p className="hidden px-3 pb-1 pt-2 text-xs text-neutral-400 md:block">{group.title}</p>
              {group.items.map((item) => (
                <NavLink key={item.to} to={item.to} className={linkClass}>
                  {item.label}
                </NavLink>
              ))}
            </div>
          ))}
        </div>
      </nav>
      <div className="min-w-0 flex-1">
        <Outlet />
      </div>
    </div>
  );
}
