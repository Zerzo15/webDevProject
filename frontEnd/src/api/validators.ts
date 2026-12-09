export const EMAIL_REGEX = /^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}$/;
export const PHONE_REGEX = /^\+?[0-9]{9,15}$/;

export function normalizeEmail(value: string): string {
  return value.trim().toLowerCase();
}

export function normalizePhone(value: string): string {
  return value.replace(/[\s-]/g, '');
}

export function validateEmailField(value: string): string | undefined {
  const trimmed = value.trim();
  if (!trimmed) return 'Vui lòng nhập email.';
  if (!EMAIL_REGEX.test(trimmed)) return 'Email không đúng định dạng.';
  return undefined;
}

export function validatePhoneField(value: string): string | undefined {
  const clean = normalizePhone(value);
  if (!clean) return 'Vui lòng nhập số điện thoại.';
  if (!PHONE_REGEX.test(clean)) return 'Số điện thoại phải gồm 9–15 chữ số.';
  return undefined;
}

export function validateNewPasswordField(value: string): string | undefined {
  if (!value || value.length <= 8) return 'Mật khẩu phải dài hơn 8 ký tự.';
  return undefined;
}

export function validateFullNameField(value: string): string | undefined {
  if (value.trim().length > 100) return 'Họ tên tối đa 100 ký tự.';
  return undefined;
}
