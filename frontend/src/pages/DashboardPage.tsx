import { useEffect, useState } from "react";
import { authenticatedFetch } from "../api/auth";
import { useAuth } from "../auth/AuthContext";
import type { AuthRole } from "../auth/session";
import BrandMark from "../components/BrandMark";

const profilePath: Record<AuthRole, string> = {
  CUSTOMER: "/api/customer/profile",
  BUSINESS_OWNER: "/api/business-owner/profile",
};

function DashboardPage({ role }: { role: AuthRole }) {
  const { session, logout } = useAuth();
  const [profileStatus, setProfileStatus] = useState(
    "Checking protected profile access...",
  );

  useEffect(() => {
    let active = true;

    authenticatedFetch(profilePath[role], {
      headers: { Accept: "application/json" },
    })
      .then((response) => {
        if (active) {
          setProfileStatus(
            response.ok
              ? `Protected profile request succeeded (HTTP ${response.status}).`
              : `Protected profile request returned HTTP ${response.status}.`,
          );
        }
      })
      .catch((error: unknown) => {
        if (active) {
          setProfileStatus(
            error instanceof Error
              ? error.message
              : "Could not reach the protected profile API.",
          );
        }
      });

    return () => {
      active = false;
    };
  }, [role]);

  const roleLabel = role === "CUSTOMER" ? "Customer" : "Business Owner";

  return (
    <main className="dashboard-page">
      <header className="dashboard-header">
        <BrandMark />
        <button className="secondary-button" onClick={logout} type="button">
          Sign out
        </button>
      </header>
      <section aria-labelledby="dashboard-title" className="dashboard-card">
        <span className="eyebrow">Protected area</span>
        <h1 id="dashboard-title">{roleLabel} dashboard</h1>
        <p>
          Signed in as <strong>{session?.email}</strong>
        </p>
        <p className="dashboard-role">Account role: {session?.role}</p>
        <div aria-live="polite" className="dashboard-api-status">
          {profileStatus}
        </div>
        <p className="dashboard-caption">
          This temporary page confirms your authenticated session. Dashboard
          features will be added separately.
        </p>
      </section>
    </main>
  );
}

export default DashboardPage;
