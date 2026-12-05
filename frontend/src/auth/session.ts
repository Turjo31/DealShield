export type AuthRole = "CUSTOMER" | "BUSINESS_OWNER" | "ADMIN";

export type AuthSession = {
  accessToken: string;
  userId: string;
  email: string;
  role: AuthRole;
};

export const AUTH_SESSION_CHANGED = "dealshield:auth-session-changed";

const SESSION_STORAGE_KEY = "dealshield.auth-session";

function isAuthSession(value: unknown): value is AuthSession {
  if (typeof value !== "object" || value === null) {
    return false;
  }

  const session = value as Record<string, unknown>;
  return (
    typeof session.accessToken === "string" &&
    session.accessToken.trim().length > 0 &&
    typeof session.userId === "string" &&
    session.userId.length > 0 &&
    typeof session.email === "string" &&
    session.email.length > 0 &&
    (session.role === "CUSTOMER" ||
      session.role === "BUSINESS_OWNER" ||
      session.role === "ADMIN")
  );
}

export function getAuthSession(): AuthSession | null {
  const storedSession = sessionStorage.getItem(SESSION_STORAGE_KEY);
  if (!storedSession) {
    return null;
  }

  let parsedSession: unknown;
  try {
    parsedSession = JSON.parse(storedSession);
  } catch {
    sessionStorage.removeItem(SESSION_STORAGE_KEY);
    return null;
  }

  if (!isAuthSession(parsedSession)) {
    sessionStorage.removeItem(SESSION_STORAGE_KEY);
    return null;
  }

  return parsedSession;
}

export function saveAuthSession(session: AuthSession): void {
  sessionStorage.setItem(SESSION_STORAGE_KEY, JSON.stringify(session));
  window.dispatchEvent(new Event(AUTH_SESSION_CHANGED));
}

export function clearAuthSession(): void {
  sessionStorage.removeItem(SESSION_STORAGE_KEY);
  window.dispatchEvent(new Event(AUTH_SESSION_CHANGED));
}
