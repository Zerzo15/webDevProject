import { createContext, useContext } from 'react';

export type UserRole = 'ADMIN' | 'STAFF' | 'CUSTOMER';

export type CurrentUser = {
  id: number;
  email: string;
  phone: string;
  fullName: string | null;
  role: UserRole;
  accountStatus: 'ACTIVE' | 'LOCKED';
  emailVerified: boolean;
  createdAt: string;
};

export type AuthContextValue = {
  user: CurrentUser | null;
  isLoading: boolean;
  isAuthenticated: boolean;
  authError: string | null;
  refreshUser: () => Promise<void>;
  retrySession: () => Promise<void>;
  setAuthenticatedToken: (token: string) => Promise<void>;
  logout: () => Promise<void>;
};

export const AuthContext = createContext<AuthContextValue | undefined>(undefined);

export function useAuth(): AuthContextValue {
  const context = useContext(AuthContext);
  if (!context) {
    throw new Error('useAuth must be used inside AuthProvider');
  }
  return context;
}
