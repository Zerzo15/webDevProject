import axios from 'axios';
import type { ApiErrorBody } from './axiosClient';

const ERROR_CODE_MESSAGES: Record<string, string> = {
  EMAIL_NOT_VERIFIED: 'Tài khoản chưa xác thực email. Vui lòng nhập mã OTP để kích hoạt.',
  'Invalid credentials': 'Email hoặc mật khẩu không chính xác.',
  'Access denied': 'Bạn không có quyền thực hiện thao tác này.',
  'Refresh token expired': 'Phiên đăng nhập đã hết hạn. Vui lòng đăng nhập lại.',
};

export function getApiErrorMessage(error: unknown, fallback: string): string {
  if (axios.isAxiosError<ApiErrorBody>(error)) {
    const data = error.response?.data;
    if (data?.error && ERROR_CODE_MESSAGES[data.error]) {
      return ERROR_CODE_MESSAGES[data.error];
    }
    if (data?.message && data.message.trim().length > 0) {
      return data.message;
    }
  }
  if (error instanceof Error && error.message.trim().length > 0) {
    return error.message;
  }
  return fallback;
}

export function getApiErrorCode(error: unknown): string | undefined {
  if (axios.isAxiosError<ApiErrorBody>(error)) {
    return error.response?.data?.error;
  }
  return undefined;
}
