import { useEffect, useState, type FormEvent } from 'react';
import { Link, useLocation, useNavigate, useSearchParams } from 'react-router-dom';
import axiosClient from '../api/axiosClient';
import { getApiErrorMessage } from '../api/errorUtils';
import { normalizeEmail, validateEmailField } from '../api/validators';
import { Button } from '../components/ui/Button';
import { Input } from '../components/ui/FormControls';

const DEFAULT_RESEND_COOLDOWN_MS = 60_000;

function cooldownStorageKey(email: string): string {
  return `welo_otp_resend_deadline_${normalizeEmail(email)}`;
}

function readStoredCooldownSeconds(email: string): number {
  if (typeof window === 'undefined' || !email.trim()) return 0;
  const raw = window.sessionStorage.getItem(cooldownStorageKey(email));
  if (!raw) return 0;
  const remaining = Math.ceil((Number(raw) - Date.now()) / 1000);
  return remaining > 0 ? remaining : 0;
}

export function VerifyOtpPage() {
  const [searchParams] = useSearchParams();
  const location = useLocation();
  const navigate = useNavigate();
  const state = location.state as { email?: string; fromRegister?: boolean } | null;

  const initialEmail = state?.email ?? searchParams.get('email') ?? '';
  const [email, setEmail] = useState(initialEmail);
  const [code, setCode] = useState('');
  const [errors, setErrors] = useState<{ email?: string; code?: string }>({});
  const [serverError, setServerError] = useState<string | null>(null);
  const [infoMessage, setInfoMessage] = useState<string | null>(
    state?.fromRegister ? 'Mã xác thực đã được gửi tới email của bạn.' : null,
  );
  const [isSubmitting, setIsSubmitting] = useState(false);
  const [isResending, setIsResending] = useState(false);

  const [deadlineMs, setDeadlineMs] = useState<number>(() => {
    if (state?.fromRegister && initialEmail.trim()) {
      const target = Date.now() + DEFAULT_RESEND_COOLDOWN_MS;
      if (typeof window !== 'undefined') {
        window.sessionStorage.setItem(cooldownStorageKey(initialEmail), String(target));
      }
      return target;
    }
    const storedSec = readStoredCooldownSeconds(initialEmail);
    return storedSec > 0 ? Date.now() + storedSec * 1000 : 0;
  });

  const [cooldown, setCooldown] = useState<number>(() =>
    deadlineMs > Date.now() ? Math.ceil((deadlineMs - Date.now()) / 1000) : 0,
  );

  useEffect(() => {
    if (deadlineMs <= Date.now()) return;
    const timer = window.setInterval(() => {
      const remaining = Math.ceil((deadlineMs - Date.now()) / 1000);
      if (remaining <= 0) {
        setCooldown(0);
        window.clearInterval(timer);
      } else {
        setCooldown(remaining);
      }
    }, 1000);
    return () => window.clearInterval(timer);
  }, [deadlineMs]);

  const validateCode = (value: string): string | undefined => {
    if (!value.trim()) return 'Vui lòng nhập mã OTP.';
    return undefined;
  };

  const handleVerify = async (e: FormEvent) => {
    e.preventDefault();
    setServerError(null);
    setInfoMessage(null);

    const emailErr = validateEmailField(email);
    const codeErr = validateCode(code);
    setErrors({ email: emailErr, code: codeErr });
    if (emailErr || codeErr) return;

    setIsSubmitting(true);
    try {
      await axiosClient.post('/user/verify-email', {
        email: normalizeEmail(email),
        code: code.trim(),
      });
      if (typeof window !== 'undefined') {
        window.sessionStorage.removeItem(cooldownStorageKey(email));
      }
      navigate('/login', {
        replace: true,
        state: { message: 'Xác thực email thành công. Bạn có thể đăng nhập ngay.' },
      });
    } catch (error) {
      setServerError(getApiErrorMessage(error, 'Xác thực OTP thất bại. Vui lòng thử lại.'));
    } finally {
      setIsSubmitting(false);
    }
  };

  const handleResend = async () => {
    setServerError(null);
    setInfoMessage(null);

    const emailErr = validateEmailField(email);
    if (emailErr) {
      setErrors((prev) => ({ ...prev, email: emailErr }));
      return;
    }

    setIsResending(true);
    try {
      const normalized = normalizeEmail(email);
      const response = await axiosClient.post<{ message?: string }>('/user/resend-verification', {
        email: normalized,
      });
      setInfoMessage(response.data?.message || 'Đã gửi lại mã OTP nếu email hợp lệ.');
      const nextDeadline = Date.now() + DEFAULT_RESEND_COOLDOWN_MS;
      if (typeof window !== 'undefined') {
        window.sessionStorage.setItem(cooldownStorageKey(normalized), String(nextDeadline));
      }
      setDeadlineMs(nextDeadline);
      setCooldown(Math.ceil(DEFAULT_RESEND_COOLDOWN_MS / 1000));
    } catch (error) {
      setServerError(getApiErrorMessage(error, 'Không thể gửi lại mã OTP lúc này.'));
    } finally {
      setIsResending(false);
    }
  };

  return (
    <main className="mx-auto flex min-h-screen max-w-md items-center px-4 py-12">
      <section className="w-full rounded-xl border border-neutral-200 bg-white p-6 shadow-sm">
        <Link to="/" className="inline-block">
          <img src="/welo-logo.webp" alt="WELO" className="h-11 w-11 object-cover" />
        </Link>
        <h1 className="mt-2 text-2xl font-bold text-neutral-900">Xác thực email (OTP)</h1>
        <p className="mt-1 text-sm text-neutral-600">
          Nhập mã OTP đã được gửi đến hộp thư của bạn để kích hoạt tài khoản.
        </p>

        {infoMessage && (
          <div role="status" className="mt-4 border border-emerald-200 bg-emerald-50 px-3 py-2.5 text-sm text-emerald-800">
            {infoMessage}
          </div>
        )}

        {serverError && (
          <div role="alert" className="mt-4 border border-red-200 bg-red-50 px-3 py-2.5 text-sm text-red-700">
            {serverError}
          </div>
        )}

        <form onSubmit={handleVerify} noValidate className="mt-5 space-y-4">
          <Input
            label="Email"
            type="email"
            placeholder="you@example.com"
            value={email}
            onChange={(e) => {
              const val = e.target.value;
              setEmail(val);
              if (errors.email) setErrors((p) => ({ ...p, email: validateEmailField(val) }));
            }}
            onBlur={() => setErrors((p) => ({ ...p, email: validateEmailField(email) }))}
            error={errors.email}
            disabled={isSubmitting || isResending}
          />

          <Input
            label="Mã OTP"
            type="text"
            inputMode="text"
            placeholder="Nhập mã OTP từ email"
            value={code}
            onChange={(e) => {
              const val = e.target.value;
              setCode(val);
              if (errors.code) setErrors((p) => ({ ...p, code: validateCode(val) }));
            }}
            onBlur={() => setErrors((p) => ({ ...p, code: validateCode(code) }))}
            error={errors.code}
            disabled={isSubmitting}
          />

          <Button type="submit" isLoading={isSubmitting} className="w-full">
            Xác thực tài khoản
          </Button>
        </form>

        <div className="mt-4 flex flex-col gap-2 border-t border-neutral-200 pt-4 text-sm">
          <Button
            type="button"
            variant="secondary"
            disabled={cooldown > 0 || isSubmitting}
            isLoading={isResending}
            onClick={() => void handleResend()}
            className="w-full"
          >
            {cooldown > 0 ? `Gửi lại mã sau ${cooldown}s` : 'Gửi lại mã OTP'}
          </Button>
          <Link to="/login" className="text-center font-medium text-neutral-600 hover:text-neutral-900">
            Quay lại đăng nhập
          </Link>
        </div>
      </section>
    </main>
  );
}
