import { Navigate, Outlet, useLocation } from 'react-router-dom';
import { useAuth } from '../context/AuthContext';
import { FullPageLoader, ErrorState } from './Loading';

export function RequireAuth() {
  const { initializing, isAuthenticated, restoreError, retryRestore, logout } = useAuth();
  const location = useLocation();

  if (initializing) return <FullPageLoader />;
  if (restoreError) return (
    <main className="auth-form-panel">
      <div>
        <ErrorState message="Your session could not be checked. Your sign-in has been kept." onRetry={retryRestore} />
        <button type="button" className="btn btn-secondary" onClick={logout}>Sign out</button>
      </div>
    </main>
  );
  if (!isAuthenticated) {
    return <Navigate to="/login" replace state={{ from: location }} />;
  }
  return <Outlet />;
}

export function RequireAdmin() {
  const { initializing, isAdmin } = useAuth();
  if (initializing) return <FullPageLoader />;
  if (!isAdmin) return <Navigate to="/dashboard" replace />;
  return <Outlet />;
}
