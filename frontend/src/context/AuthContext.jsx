import { createContext, useCallback, useContext, useEffect, useMemo, useState } from 'react';
import { TOKEN_KEY } from '../services/api';
import { authService } from '../services/authService';

const AuthContext = createContext(null);

// A stale token must not trigger a slow /auth/me call against a sleeping backend.
// Expiry is only a local convenience check; the server still validates every token.
function isTokenExpired(token) {
  try {
    const payload = token.split('.')[1];
    const claims = JSON.parse(atob(payload.replace(/-/g, '+').replace(/_/g, '/')));
    return typeof claims.exp === 'number' && claims.exp * 1000 <= Date.now();
  } catch {
    return false;
  }
}

export function AuthProvider({ children }) {
  const [token, setToken] = useState(() => {
    const stored = localStorage.getItem(TOKEN_KEY);
    if (stored && isTokenExpired(stored)) {
      localStorage.removeItem(TOKEN_KEY);
      return null;
    }
    return stored;
  });
  const [user, setUser] = useState(null);
  const [initializing, setInitializing] = useState(true);
  const [restoreError, setRestoreError] = useState(false);
  const [restoreAttempt, setRestoreAttempt] = useState(0);
  const retryRestore = useCallback(() => {
    setRestoreError(false);
    setInitializing(true);
    setRestoreAttempt((attempt) => attempt + 1);
  }, []);

  const clearSession = useCallback(() => {
    localStorage.removeItem(TOKEN_KEY);
    setToken(null);
    setUser(null);
    setRestoreError(false);
  }, []);

  useEffect(() => {
    let active = true;
    async function restoreSession() {
      if (!token) {
        setInitializing(false);
        return;
      }
      try {
        const profile = await authService.me();
        if (active) setUser(profile);
      } catch (error) {
        if (active) {
          if (error?.response?.status === 401) clearSession();
          else setRestoreError(true);
        }
      } finally {
        if (active) setInitializing(false);
      }
    }
    restoreSession();
    return () => {
      active = false;
    };
  }, [token, clearSession, restoreAttempt]);

  useEffect(() => {
    const onUnauthorized = () => clearSession();
    window.addEventListener('uniconnect:unauthorized', onUnauthorized);
    return () => window.removeEventListener('uniconnect:unauthorized', onUnauthorized);
  }, [clearSession]);

  const applyAuth = useCallback((authResponse) => {
    localStorage.setItem(TOKEN_KEY, authResponse.token);
    setToken(authResponse.token);
    setUser(authResponse.user);
  }, []);

  const login = useCallback(
    async (credentials) => {
      const response = await authService.login(credentials);
      applyAuth(response);
      return response.user;
    },
    [applyAuth]
  );

  const register = useCallback(
    async (payload) => {
      const response = await authService.register(payload);
      if (response.token) applyAuth(response);
      return response;
    },
    [applyAuth]
  );

  const logout = useCallback(() => {
    clearSession();
  }, [clearSession]);

  const updateUser = useCallback(
    (updatedUser) => {
      setUser(updatedUser);
    },
    []
  );

  const value = useMemo(
    () => ({
      user,
      token,
      initializing,
      restoreError,
      retryRestore,
      isAuthenticated: Boolean(user),
      isAdmin: user?.role === 'ADMIN',
      login,
      register,
      logout,
      updateUser,
    }),
    [user, token, initializing, restoreError, retryRestore, login, register, logout, updateUser]
  );

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth() {
  const context = useContext(AuthContext);
  if (!context) throw new Error('useAuth must be used within AuthProvider');
  return context;
}
