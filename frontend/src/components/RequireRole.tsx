import type { ReactNode } from "react";
import { Navigate } from "react-router-dom";
import { useAuth } from "../auth/AuthContext";
import type { AuthRole } from "../auth/session";

export function dashboardPath(role: AuthRole): string {
  switch (role) {
    case "CUSTOMER":
      return "/customer/dashboard";
    case "BUSINESS_OWNER":
      return "/business-owner/dashboard";
    case "ADMIN":
      return "/admin/dashboard";
  }
}

export function RequireRole({
  role,
  children,
}: {
  role: AuthRole;
  children: ReactNode;
}) {
  const { session } = useAuth();

  if (!session) {
    return <Navigate to="/login" replace />;
  }

  if (session.role !== role) {
    return <Navigate to={dashboardPath(session.role)} replace />;
  }

  return children;
}

export function PublicOnlyRoute({ children }: { children: ReactNode }) {
  const { session } = useAuth();
  return session ? (
    <Navigate to={dashboardPath(session.role)} replace />
  ) : (
    children
  );
}
