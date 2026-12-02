import {
  createContext,
  useCallback,
  useContext,
  useEffect,
  useState,
  type ReactNode,
} from "react";
import { login, type LoginRequest } from "../api/auth";
import {
  AUTH_SESSION_CHANGED,
  clearAuthSession,
  getAuthSession,
  saveAuthSession,
  type AuthSession,
} from "./session";

type AuthContextValue = {
  session: AuthSession | null;
  signIn: (request: LoginRequest) => Promise<AuthSession>;
  logout: () => void;
};

const AuthContext = createContext<AuthContextValue | null>(null);

export function AuthProvider({ children }: { children: ReactNode }) {
  const [session, setSession] = useState<AuthSession | null>(() =>
    getAuthSession(),
  );

  useEffect(() => {
    function syncSession() {
      setSession(getAuthSession());
    }

    window.addEventListener(AUTH_SESSION_CHANGED, syncSession);
    return () => window.removeEventListener(AUTH_SESSION_CHANGED, syncSession);
  }, []);

  const signIn = useCallback(async (request: LoginRequest) => {
    const authenticatedSession = await login(request);
    saveAuthSession(authenticatedSession);
    setSession(authenticatedSession);
    return authenticatedSession;
  }, []);

  const logout = useCallback(() => {
    clearAuthSession();
    setSession(null);
  }, []);

  return (
    <AuthContext.Provider value={{ session, signIn, logout }}>
      {children}
    </AuthContext.Provider>
  );
}

export function useAuth(): AuthContextValue {
  const context = useContext(AuthContext);
  if (!context) {
    throw new Error("useAuth must be used within an AuthProvider.");
  }
  return context;
}
