import { useEffect, useRef, useState } from 'react';
import { Link, useNavigate } from 'react-router';
import { ClipboardList, LayoutDashboard, LogIn, LogOut, Ticket, User, UserPlus } from 'lucide-react';

import { useAuth } from '../../auth/AuthContext';

const itemClass = 'flex min-h-[44px] w-full items-center gap-3 px-4 text-left text-sm hover:bg-neutral-100';

/** Icon tài khoản + menu thả xuống theo vai trò. */
export function AccountMenu() {
  const { user, isAuthenticated, logout } = useAuth();
  const navigate = useNavigate();
  const [open, setOpen] = useState(false);
  const ref = useRef<HTMLDivElement>(null);

  useEffect(() => {
    if (!open) return;
    const onPointer = (event: MouseEvent) => {
      if (ref.current && !ref.current.contains(event.target as Node)) setOpen(false);
    };
    const onKey = (event: KeyboardEvent) => {
      if (event.key === 'Escape') setOpen(false);
    };
    document.addEventListener('mousedown', onPointer);
    document.addEventListener('keydown', onKey);
    return () => {
      document.removeEventListener('mousedown', onPointer);
      document.removeEventListener('keydown', onKey);
    };
  }, [open]);

  const close = () => setOpen(false);
  const handleLogout = async () => {
    close();
    try {
      await logout();
    } finally {
      navigate('/', { replace: true });
    }
  };

  return (
    <div ref={ref} className="relative">
      <button
        type="button"
        aria-label="Tài khoản"
        aria-haspopup="menu"
        aria-expanded={open}
        onClick={() => setOpen((value) => !value)}
        className="grid min-h-[44px] min-w-[44px] place-items-center rounded-full hover:bg-neutral-100"
      >
        <User className="h-5 w-5" />
      </button>
      {open && (
        <div role="menu" className="absolute right-0 top-full z-40 mt-2 w-60 overflow-hidden rounded-lg border border-neutral-300 bg-white shadow-lg">
          <p className="truncate border-b border-neutral-200 px-4 py-3 text-xs text-neutral-500">
            {isAuthenticated && user ? user.fullName || user.email : 'Chưa đăng nhập'}
          </p>
          {!isAuthenticated && (
            <>
              <Link role="menuitem" to="/login" onClick={close} className={itemClass}><LogIn className="h-4 w-4" />Đăng nhập</Link>
              <Link role="menuitem" to="/register" onClick={close} className={itemClass}><UserPlus className="h-4 w-4" />Đăng ký</Link>
            </>
          )}
          {isAuthenticated && user && (
            <>
              <Link role="menuitem" to="/profile" onClick={close} className={itemClass}><User className="h-4 w-4" />Hồ sơ cá nhân</Link>
              {user.role === 'CUSTOMER' && (
                <>
                  <Link role="menuitem" to="/orders" onClick={close} className={itemClass}><ClipboardList className="h-4 w-4" />Đơn hàng của tôi</Link>
                  <Link role="menuitem" to="/vouchers" onClick={close} className={itemClass}><Ticket className="h-4 w-4" />Voucher của tôi</Link>
                </>
              )}
              {user.role === 'STAFF' && (
                <Link role="menuitem" to="/staff/orders" onClick={close} className={itemClass}><LayoutDashboard className="h-4 w-4" />Xử lý đơn hàng</Link>
              )}
              {user.role === 'ADMIN' && (
                <Link role="menuitem" to="/admin/products" onClick={close} className={itemClass}><LayoutDashboard className="h-4 w-4" />Quản trị</Link>
              )}
              <button role="menuitem" type="button" onClick={() => void handleLogout()} className={`${itemClass} border-t border-neutral-200`}>
                <LogOut className="h-4 w-4" />Đăng xuất
              </button>
            </>
          )}
        </div>
      )}
    </div>
  );
}
