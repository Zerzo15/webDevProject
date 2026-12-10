import { useState } from 'react';
import { BrowserRouter, Routes, Route } from 'react-router-dom';
import { ErrorBoundary } from './components/ui/ErrorBoundary';
import { AppShell } from './components/layout/AppShell';
import { AdminLayout } from './components/layout/AdminLayout';
import { StaffLayout } from './components/layout/StaffLayout';
import { AuthProvider } from './auth/AuthProvider';
import { RequireAuth } from './auth/RequireAuth';
import { Button } from './components/ui/Button';
import { Input, Select, Checkbox } from './components/ui/FormControls';
import { Badge, EmptyState, Skeleton, Spinner, Toast } from './components/ui/Feedback';
import { ConfirmDialog } from './components/ui/Modal';
import { LoginPage } from './pages/LoginPage';
import { NotFoundPage } from './pages/NotFoundPage';
import { VouchersPage } from './pages/VouchersPage';
import { CheckoutPage } from './pages/CheckoutPage';
import { CartPage } from './pages/CartPage';
import { MyOrdersPage } from './pages/MyOrdersPage';
import { OrderDetailPage } from './pages/OrderDetailPage';
import { StaffOrdersPage } from './pages/staff/StaffOrdersPage';
import { StaffOrderDetailPage } from './pages/staff/StaffOrderDetailPage';
import { StaffInventoryPage } from './pages/staff/StaffInventoryPage';
import { CategoriesPage } from './pages/admin/CategoriesPage';
import { ProductsPage } from './pages/admin/ProductsPage';
import { ProfilePage } from './pages/ProfilePage';
import { RegisterPage } from './pages/RegisterPage';
import { VerifyOtpPage } from './pages/VerifyOtpPage';
import { AdminUsersPage } from './pages/AdminUsersPage';
import { AdminVouchersPage } from './pages/admin/AdminVouchersPage';
import { HomePage } from './pages/shop/HomePage';
import { ProductListPage } from './pages/shop/ProductListPage';
import { ProductDetailPage } from './pages/shop/ProductDetailPage';

function ComponentShowcase() {
  const [confirmOpen, setConfirmOpen] = useState(false);
  const [toastMsg, setToastMsg] = useState<string | null>(null);

  return (
    <div className="max-w-4xl mx-auto p-6 space-y-6">
      <h1 className="text-2xl font-bold">WELO UI Kit (D2-2)</h1>
      <div className="flex flex-wrap gap-3 items-center">
        <Button onClick={() => { setToastMsg('Đã lưu thành công!'); setTimeout(() => setToastMsg(null), 2000); }}>Primary & Toast</Button>
        <Button variant="secondary">Secondary</Button>
        <Button variant="danger" onClick={() => setConfirmOpen(true)}>Confirm Dialog</Button>
        <Badge color="green">ACTIVE</Badge>
        <Badge color="red">LOCKED</Badge>
        <Spinner />
      </div>
      <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
        <Input label="Tên sản phẩm" placeholder="Áo thun Airism" error="Ví dụ lỗi inline" />
        <Select label="Danh mục">
          <option>Nam</option>
          <option>Nữ</option>
        </Select>
      </div>
      <Checkbox label="Đang hoạt động" defaultChecked />
      <Skeleton className="h-12 w-full" />
      <EmptyState title="Chưa có dữ liệu" description="Thử xóa bộ lọc hoặc tạo mục mới." actionLabel="Tạo mới" onAction={() => {}} />
      <ConfirmDialog
        open={confirmOpen}
        onClose={() => setConfirmOpen(false)}
        onConfirm={() => setConfirmOpen(false)}
        title="Xác nhận xóa?"
        message="Hành động này sẽ chuyển mục vào thùng rác."
      />
      <Toast message={toastMsg} />
    </div>
  );
}

export default function App() {
  return (
    <ErrorBoundary>
      <BrowserRouter>
        <AuthProvider>
          <Routes>
            <Route path="/login" element={<LoginPage />} />
            <Route path="/register" element={<RegisterPage />} />
            <Route path="/verify-otp" element={<VerifyOtpPage />} />
            <Route element={<AppShell />}>
              <Route path="/" element={<HomePage />} />
              <Route path="/products" element={<ProductListPage />} />
              <Route path="/products/:id" element={<ProductDetailPage />} />
              <Route path="/showcase" element={<ComponentShowcase />} />
              <Route element={<RequireAuth />}>
                <Route element={<RequireAuth allowedRoles={['CUSTOMER']} />}>
                  <Route path="/cart" element={<CartPage />} />
                  <Route path="/vouchers" element={<VouchersPage />} />
                  <Route path="/checkout" element={<CheckoutPage />} />
                  <Route path="/orders" element={<MyOrdersPage />} />
                  <Route path="/orders/:id" element={<OrderDetailPage />} />
                </Route>
                <Route path="/profile" element={<ProfilePage />} />
                <Route element={<RequireAuth allowedRoles={['ADMIN', 'STAFF']} />}>
                  <Route path="/staff" element={<StaffLayout />}>
                    <Route path="orders" element={<StaffOrdersPage />} />
                    <Route path="orders/:id" element={<StaffOrderDetailPage />} />
                    <Route path="inventory" element={<StaffInventoryPage />} />
                  </Route>
                </Route>
                <Route element={<RequireAuth allowedRoles={['ADMIN']} />}>
                  <Route path="/admin" element={<AdminLayout />}>
                    <Route path="categories" element={<CategoriesPage />} />
                    <Route path="products" element={<ProductsPage />} />
                    <Route path="users" element={<AdminUsersPage />} />
                    <Route path="vouchers" element={<AdminVouchersPage />} />
                  </Route>
                </Route>
              </Route>
            </Route>
            <Route path="*" element={<NotFoundPage />} />
          </Routes>
        </AuthProvider>
      </BrowserRouter>
    </ErrorBoundary>
  );
}