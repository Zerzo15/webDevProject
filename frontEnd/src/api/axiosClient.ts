import axios, {
  type AxiosError,
  type InternalAxiosRequestConfig,
} from 'axios';

export type ApiErrorBody = {
  timestamp?: string;
  status?: string;
  error?: string;
  message?: string;
};

export type TokenResponse = {
  accessToken: string;
};

type RetriableRequestConfig = InternalAxiosRequestConfig & {
  _retry?: boolean;
};

let accessToken: string | null = null;
let refreshPromise: Promise<string> | null = null;

export const setAccessToken = (token: string | null): void => {
  accessToken = token;
};

export const getAccessToken = (): string | null => accessToken;

const axiosClient = axios.create({
  baseURL: '/api',
  withCredentials: true,
  headers: { 'Content-Type': 'application/json' },
});

const refreshClient = axios.create({
  baseURL: '/api',
  withCredentials: true,
  headers: { 'Content-Type': 'application/json' },
});

const readXsrfToken = (): string | undefined => {
  if (typeof document === 'undefined') return undefined;

  const cookie = document.cookie
    .split('; ')
    .find((row) => row.startsWith('XSRF-TOKEN='))
    ?.slice('XSRF-TOKEN='.length);

  return cookie ? decodeURIComponent(cookie) : undefined;
};

const addRequestHeaders = (config: InternalAxiosRequestConfig) => {
  if (accessToken) {
    config.headers.Authorization = `Bearer ${accessToken}`;
  }

  const xsrfToken = readXsrfToken();
  if (xsrfToken) {
    config.headers['X-XSRF-TOKEN'] = xsrfToken;
  }

  return config;
};

axiosClient.interceptors.request.use(addRequestHeaders);
refreshClient.interceptors.request.use(addRequestHeaders);

const refreshAccessToken = async (): Promise<string> => {
  if (!refreshPromise) {
    refreshPromise = refreshClient
      .post<TokenResponse>('/user/refresh-token')
      .then(({ data }) => {
        if (!data.accessToken) {
          throw new Error('Refresh response did not contain an access token');
        }
        setAccessToken(data.accessToken);
        return data.accessToken;
      })
      .finally(() => {
        refreshPromise = null;
      });
  }

  return refreshPromise;
};

// `/user/me` is the session bootstrap: an anonymous visitor must stay on the
// public storefront instead of being sent to /login by the refresh failure path.
const shouldSkipRefresh = (url: string | undefined): boolean =>
  ['/user/login', '/user/register', '/user/verify-email', '/user/resend-verification', '/user/refresh-token', '/user/logout', '/user/me']
    .some((path) => url?.includes(path));

axiosClient.interceptors.response.use(
  (response) => response,
  async (error: AxiosError<ApiErrorBody>) => {
    const original = error.config as RetriableRequestConfig | undefined;
    if (
      error.response?.status !== 401
      || !original
      || original._retry
      || shouldSkipRefresh(original.url)
    ) {
      return Promise.reject(error);
    }

    original._retry = true;
    try {
      const token = await refreshAccessToken();
      original.headers.Authorization = `Bearer ${token}`;
      return axiosClient(original);
    } catch (refreshError) {
      setAccessToken(null);
      if (typeof window !== 'undefined' && window.location.pathname !== '/login') {
        window.location.assign('/login');
      }
      return Promise.reject(refreshError);
    }
  },
);

export default axiosClient;
