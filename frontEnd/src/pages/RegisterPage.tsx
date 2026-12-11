import { useState, type FormEvent } from 'react';
import { Link, Navigate, useNavigate } from 'react-router-dom';
import axiosClient from '../api/axiosClient';
import { getApiErrorMessage } from '../api/errorUtils';
import {
  normalizeEmail,
  normalizePhone,
  validateEmailField,
  validateNewPasswordField,
  validatePhoneField,
} from '../api/validators';
import { useAuth } from '../auth/AuthContext';
import { Button } from '../components/ui/Button';
import { Input } from '../components/ui/FormControls';

type RegisterErrors = {
  email?: string;
  phone?: string;
  password?: string;
  confirmPassword?: string;
};

export function RegisterPage() {
  const { isAuthenticated, isLoading: authLoading } = useAuth();
  const navigate = useNavigate();

  const [email, setEmail] = useState('');
  const [phone, setPhone] = useState('');
  const [password, setPassword] = useState('');
  const [confirmPassword, setConfirmPassword] = useState('');
  const [errors, setErrors] = useState<RegisterErrors>({});
  const [serverError, setServerError] = useState<string | null>(null);
  const [isSubmitting, setIsSubmitting] = useState(false);

  if (!authLoading && isAuthenticated) {
    return <Navigate to="/profile" replace />;
  }

  const validateConfirmPassword = (value: string, pwd: string): string | undefined => {
    if (!value) return 'Vui lòng nhập lại mật khẩu.';
    if (value !== pwd) return 'Mật khẩu xác nhận không khớp.';
    return undefined;
  };

  const handleSubmit = async (e: FormEvent) => {
    e.preventDefault();
    setServerError(null);

    const nextErrors: RegisterErrors = {
      email: validateEmailField(email),
      phone: validatePhoneField(phone),
      password: validateNewPasswordField(password),
      confirmPassword: validateConfirmPassword(confirmPassword, password),
    };
    setErrors(nextErrors);
    if (Object.values(nextErrors).some(Boolean)) return;

    const normalizedEmail = normalizeEmail(email);

    setIsSubmitting(true);
    try {
      await axiosClient.post('/user/register', {
        email: normalizedEmail,
        phone: normalizePhone(phone),
        password,
      });
      navigate(`/verify-otp?email=${encodeURIComponent(normalizedEmail)}`, {
        replace: true,
        state: { email: normalizedEmail, fromRegister: true },
      });
    } catch (error) {
      setServerError(getApiErrorMessage(error, 'Đăng ký thất bại. Vui lòng kiểm tra lại thông tin.'));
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
        <h1 className="mt-2 text-2xl font-bold text-neutral-900">Đăng ký tài khoản</h1>
        <p className="mt-1 text-sm text-neutral-600">
          Sau khi đăng ký, hệ thống sẽ gửi mã OTP tới email của bạn để kích hoạt.
        </p>

        {serverError && (
          <div role="alert" className="mt-4 border border-red-200 bg-red-50 px-3 py-2.5 text-sm text-red-700">
            {serverError}
          </div>
        )}

        <form onSubmit={handleSubmit} noValidate className="mt-5 space-y-4">
          <Input
            label="Email"
            type="email"
            autoComplete="email"
            placeholder="you@example.com"
            value={email}
            onChange={(e) => {
              const val = e.target.value;
              setEmail(val);
              if (errors.email) setErrors((p) => ({ ...p, email: validateEmailField(val) }));
            }}
            onBlur={() => setErrors((p) => ({ ...p, email: validateEmailField(email) }))}
            error={errors.email}
            disabled={isSubmitting}
          />

          <Input
            label="Số điện thoại"
            type="tel"
            autoComplete="tel"
            placeholder="0901234567"
            value={phone}
            onChange={(e) => {
              const val = e.target.value;
              setPhone(val);
              if (errors.phone) setErrors((p) => ({ ...p, phone: validatePhoneField(val) }));
            }}
            onBlur={() => setErrors((p) => ({ ...p, phone: validatePhoneField(phone) }))}
            error={errors.phone}
            disabled={isSubmitting}
          />

          <Input
            label="Mật khẩu"
            type="password"
            autoComplete="new-password"
            placeholder="Tối thiểu 9 ký tự"
            value={password}
            onChange={(e) => {
              const val = e.target.value;
              setPassword(val);
              setErrors((p) => ({
                ...p,
                password: p.password ? validateNewPasswordField(val) : p.password,
                confirmPassword: confirmPassword || p.confirmPassword
                  ? validateConfirmPassword(confirmPassword, val)
                  : p.confirmPassword,
              }));
            }}
            onBlur={() => setErrors((p) => ({ ...p, password: validateNewPasswordField(password) }))}
            error={errors.password}
            disabled={isSubmitting}
          />

          <Input
            label="Xác nhận mật khẩu"
            type="password"
            autoComplete="new-password"
            placeholder="Nhập lại mật khẩu"
            value={confirmPassword}
            onChange={(e) => {
              const val = e.target.value;
              setConfirmPassword(val);
              if (errors.confirmPassword) {
                setErrors((p) => ({ ...p, confirmPassword: validateConfirmPassword(val, password) }));
              }
            }}
            onBlur={() => setErrors((p) => ({ ...p, confirmPassword: validateConfirmPassword(confirmPassword, password) }))}
            error={errors.confirmPassword}
            disabled={isSubmitting}
          />

          <Button type="submit" isLoading={isSubmitting} className="w-full">
            Đăng ký & nhận mã OTP
          </Button>
        </form>

        <div className="mt-5 flex items-center justify-between border-t border-neutral-200 pt-4 text-sm text-neutral-600">
          <span>Đã có tài khoản?</span>
          <Link to="/login" className="font-semibold text-[#e60012] hover:underline">
            Đăng nhập
          </Link>
        </div>
      </section>
    </main>
  );
}
