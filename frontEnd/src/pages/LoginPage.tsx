import { useState, type FormEvent } from 'react';
import { Link, Navigate, useLocation } from 'react-router-dom';
import axiosClient, { setAccessToken, type TokenResponse } from '../api/axiosClient';
import { getApiErrorCode, getApiErrorMessage } from '../api/errorUtils';
import { normalizeEmail, validateEmailField } from '../api/validators';
import { useAuth } from '../auth/AuthContext';
import { Button } from '../components/ui/Button';
import { Input } from '../components/ui/FormControls';

type FromLocation = {
  pathname?: string;
  search?: string;
  hash?: string;
};

/** Trang đầu của từng vai trò khi đăng nhập mà không có trang cũ để quay lại. */
function homeFor(role: string | undefined): string {
  if (role === 'ADMIN') return '/admin/products';
  if (role === 'STAFF') return '/staff/orders';
  return '/';
}

export function LoginPage() {
  const { isAuthenticated, isLoading: authLoading, setAuthenticatedToken, user } = useAuth();
  const location = useLocation();
  const state = location.state as { from?: FromLocation; message?: string } | null;

  const [loginId, setLoginId] = useState('');
  const [password, setPassword] = useState('');
  const [fieldErrors, setFieldErrors] = useState<{ loginId?: string; password?: string }>({});
  const [serverError, setServerError] = useState<string | null>(null);
  const [needsVerification, setNeedsVerification] = useState(false);
  const [isSubmitting, setIsSubmitting] = useState(false);

  const from = state?.from;
  const redirectTarget = from?.pathname && from.pathname !== '/login'
    ? `${from.pathname}${from.search ?? ''}${from.hash ?? ''}`
    : homeFor(user?.role);

  if (!authLoading && isAuthenticated) {
    return <Navigate to={redirectTarget} replace />;
  }

  const validatePassword = (value: string): string | undefined => {
    if (!value) return 'Vui lòng nhập mật khẩu.';
    return undefined;
  };

  const handleSubmit = async (e: FormEvent) => {
    e.preventDefault();
    setServerError(null);
    setNeedsVerification(false);

    const loginIdError = validateEmailField(loginId);
    const passwordError = validatePassword(password);
    setFieldErrors({ loginId: loginIdError, password: passwordError });
    if (loginIdError || passwordError) return;

    setIsSubmitting(true);
    let token: string;
    try {
      const response = await axiosClient.post<TokenResponse>('/user/login', {
        loginId: normalizeEmail(loginId),
        password,
      });
      token = response.data.accessToken;
    } catch (error) {
      const code = getApiErrorCode(error);
      if (code === 'EMAIL_NOT_VERIFIED') {
        setNeedsVerification(true);
      }
      setServerError(getApiErrorMessage(error, 'Đăng nhập thất bại. Vui lòng thử lại.'));
      setIsSubmitting(false);
      return;
    }

    try {
      // Đăng nhập xong, <Navigate> ở trên tự chuyển đi theo vai trò.
      await setAuthenticatedToken(token);
    } catch {
      setAccessToken(null);
      setServerError('Đăng nhập thành công nhưng không thể tải thông tin tài khoản. Vui lòng thử lại.');
    } finally {
      setIsSubmitting(false);
    }
  };

  return (
    <main className="mx-auto flex min-h-screen max-w-md items-center px-4 py-12">
      <section className="w-full rounded-xl border border-neutral-200 bg-white p-6 shadow-sm">
        <Link to="/" className="inline-block">
          <img src="/welo-logo.webp" alt="WELO" className="h-11 w-11 object-cover" />
        </Link>
        <h1 className="mt-2 text-2xl font-bold text-neutral-900">Đăng nhập</h1>
        <p className="mt-1 text-sm text-neutral-600">
          Đăng nhập bằng email đã đăng ký để mua sắm hoặc quản lý đơn hàng.
        </p>

        {state?.message && (
          <div role="status" className="mt-4 border border-emerald-200 bg-emerald-50 px-3 py-2.5 text-sm text-emerald-800">
            {state.message}
          </div>
        )}

        {serverError && (
          <div role="alert" className="mt-4 border border-red-200 bg-red-50 px-3 py-2.5 text-sm text-red-700">
            <p>{serverError}</p>
            {needsVerification && (
              <Link
                to={`/verify-otp?email=${encodeURIComponent(normalizeEmail(loginId))}`}
                className="mt-1 inline-block font-semibold underline hover:text-red-900"
              >
                Đi tới trang xác thực OTP →
              </Link>
            )}
          </div>
        )}

        <form onSubmit={handleSubmit} noValidate className="mt-5 space-y-4">
          <Input
            label="Email"
            type="email"
            autoComplete="email"
            placeholder="you@example.com"
            value={loginId}
            onChange={(e) => {
              const val = e.target.value;
              setLoginId(val);
              if (fieldErrors.loginId) {
                setFieldErrors((prev) => ({ ...prev, loginId: validateEmailField(val) }));
              }
            }}
            onBlur={() => setFieldErrors((prev) => ({ ...prev, loginId: validateEmailField(loginId) }))}
            error={fieldErrors.loginId}
            disabled={isSubmitting}
          />

          <Input
            label="Mật khẩu"
            type="password"
            autoComplete="current-password"
            placeholder="••••••••"
            value={password}
            onChange={(e) => {
              const val = e.target.value;
              setPassword(val);
              if (fieldErrors.password) {
                setFieldErrors((prev) => ({ ...prev, password: validatePassword(val) }));
              }
            }}
            onBlur={() => setFieldErrors((prev) => ({ ...prev, password: validatePassword(password) }))}
            error={fieldErrors.password}
            disabled={isSubmitting}
          />

          <Button type="submit" isLoading={isSubmitting} className="w-full">
            Đăng nhập
          </Button>
        </form>

        <div className="mt-5 flex items-center justify-between border-t border-neutral-200 pt-4 text-sm text-neutral-600">
          <span>Chưa có tài khoản?</span>
          <Link to="/register" className="font-semibold text-[#e60012] hover:underline">
            Đăng ký ngay
          </Link>
        </div>
      </section>
    </main>
  );
}
