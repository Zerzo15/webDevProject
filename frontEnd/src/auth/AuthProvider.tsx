import {
  useCallback,
  useEffect,
  useMemo,
  useState,
  type ReactNode,
} from 'react';
import axios from 'axios';

import axiosClient, {
  getAccessToken,
  refreshAccessToken,
  setAccessToken,
} from '../api/axiosClient';
import { AuthContext, type AuthContextValue, type CurrentUser } from './AuthContext';

const SESSION_ERROR = 'Could not verify your session. Check your connection and try again.';

export function AuthProvider({ children }: { children: ReactNode }) {
  const [user, setUser] = useState<CurrentUser | null>(null);
  const [isLoading, setIsLoading] = useState(true);
  const [authError, setAuthError] = useState<string | null>(null);

  const refreshUser = useCallback(async () => {
    setAuthError(null);
    try {
      if (!getAccessToken()) {
        await refreshAccessToken();
      }
      try {
        const response = await axiosClient.get<CurrentUser>('/user/me');
        setUser(response.data);
      } catch (error) {
        if (axios.isAxiosError(error) && error.response?.status === 401) {
          await refreshAccessToken();
          const response = await axiosClient.get<CurrentUser>('/user/me');
          setUser(response.data);
          return;
        }
        throw error;
      }
    } catch (error) {
      if (axios.isAxiosError(error) && [401, 403].includes(error.response?.status ?? 0)) {
        setAccessToken(null);
        setUser(null);
        return;
      }
      setAuthError(SESSION_ERROR);
      throw error;
    }
  }, []);

  useEffect(() => {
    void Promise.resolve()
      .then(refreshUser)
      .catch(() => undefined)
      .finally(() => setIsLoading(false));
  }, [refreshUser]);

  const retrySession = useCallback(async () => {
    setIsLoading(true);
    try {
      await refreshUser();
    } catch {
      // The error is exposed through authError for the route guard to render.
    } finally {
      setIsLoading(false);
    }
  }, [refreshUser]);

  const setAuthenticatedToken = useCallback(async (token: string) => {
    setAccessToken(token);
    await refreshUser();
  }, [refreshUser]);

  const logout = useCallback(async () => {
    try {
      await axiosClient.post('/user/logout');
    } finally {
      setAccessToken(null);
      setUser(null);
    }
  }, []);

  const value = useMemo<AuthContextValue>(() => ({
    user,
    isLoading,
    isAuthenticated: user !== null,
    authError,
    refreshUser,
    retrySession,
    setAuthenticatedToken,
    logout,
  }), [authError, isLoading, logout, refreshUser, retrySession, setAuthenticatedToken, user]);

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}
