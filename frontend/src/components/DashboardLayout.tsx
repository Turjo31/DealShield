import type { ReactNode } from "react";
import { NavLink } from "react-router-dom";
import { useAuth } from "../auth/AuthContext";
import type { ProfileRole } from "../api/profile";
import BrandMark from "./BrandMark";
import NotificationCenter from "./NotificationCenter";

type DashboardLayoutProps = {
  role: ProfileRole;
  children: ReactNode;
};

function DashboardLayout({ role, children }: DashboardLayoutProps) {
  const { logout } = useAuth();
  const roleLabel = role === "CUSTOMER" ? "Customer" : "Business owner";
  const dashboardPath =
    role === "CUSTOMER" ? "/customer/dashboard" : "/business-owner/dashboard";
  const profilePath =
    role === "CUSTOMER" ? "/customer/profile" : "/business-owner/profile";
  const requestsPath =
    role === "CUSTOMER"
      ? "/customer/payment-requests"
      : "/business-owner/payment-requests";

  return (
    <div className="dashboard-page">
      <header className="dashboard-header">
        <BrandMark />
        <nav aria-label={`${roleLabel} menu`} className="dashboard-nav">
          <NavLink
            className={({ isActive }) =>
              `dashboard-nav-link${isActive ? " dashboard-nav-link-active" : ""}`
            }
            end
            to={dashboardPath}
          >
            Dashboard
          </NavLink>
          <NavLink
            className={({ isActive }) =>
              `dashboard-nav-link${isActive ? " dashboard-nav-link-active" : ""}`
            }
            to={profilePath}
          >
            Profile
          </NavLink>
          {role === "CUSTOMER" ? (
            <>
              <NavLink
                className={({ isActive }) =>
                  `dashboard-nav-link${isActive ? " dashboard-nav-link-active" : ""}`
                }
                to="/customer/payment-requests"
              >
                Payment requests
              </NavLink>
              <NavLink
                className={({ isActive }) =>
                  `dashboard-nav-link${isActive ? " dashboard-nav-link-active" : ""}`
                }
                to="/customer/transactions"
              >
                Transactions
              </NavLink>
            </>
          ) : (
            <>
              <NavLink
                className={({ isActive }) =>
                  `dashboard-nav-link${isActive ? " dashboard-nav-link-active" : ""}`
                }
                end
                to={requestsPath}
              >
                Send request
              </NavLink>
              <a
                className="dashboard-nav-link"
                href={`${requestsPath}#sent-requests`}
              >
                Requests sent
              </a>
            </>
          )}
        </nav>
        <div className="dashboard-header-actions">
          <NotificationCenter role={role} />
          <span className="dashboard-account-role">{roleLabel} account</span>
          <button className="secondary-button" onClick={logout} type="button">
            Sign out
          </button>
        </div>
      </header>
      {children}
      <footer className="dashboard-footer">
        <span>© {new Date().getFullYear()} DealShield</span>
        <span>Simulated payments only; no real funds are moved</span>
      </footer>
    </div>
  );
}

export default DashboardLayout;
