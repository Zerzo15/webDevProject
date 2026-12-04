import { Navigate, Outlet, useLocation } from 'react-router-dom';

import { useAuth, type UserRole } from './AuthContext';

export function RequireAuth({ allowedRoles }: { allowedRoles?: UserRole[] }) {
  const {
    authError,
    isAuthenticated,
    isLoading,
    retrySession,
    user,
  } = useAuth();
  const location = useLocation();

  if (isLoading) {
    return <p className="p-6 text-neutral-600" role="status">Loading session…</p>;
  }

  if (authError) {
    return (
      <main className="mx-auto max-w-lg p-6">
        <h1 className="text-xl font-semibold">Unable to verify your session</h1>
        <p className="mt-2 text-neutral-600">{authError}</p>
        <button
          type="button"
          onClick={() => void retrySession()}
          className="mt-4 rounded-md bg-neutral-900 px-4 py-2 text-white"
        >
          Retry
        </button>
      </main>
    );
  }

  if (!isAuthenticated) {
    return <Navigate to="/login" replace state={{ from: location }} />;
  }

  if (allowedRoles && user && !allowedRoles.includes(user.role)) {
    return <Navigate to="/" replace />;
  }

  return <Outlet />;
}
