import { useEffect, useState } from "react";
import {
  getAdminPaymentRequests,
  getAdminTransactions,
  getAdminUsers,
  type AdminPaymentRequest,
  type AdminTransaction,
  type AdminUser,
} from "../api/admin";
import { useAuth } from "../auth/AuthContext";
import BrandMark from "../components/BrandMark";
import {
  Link,
  Navigate,
  NavLink,
  useLocation,
} from "react-router-dom";

type AdminSection = "dashboard" | "users" | "payment-requests" | "transactions";

type AdminData =
  | { section: "users"; rows: AdminUser[] }
  | { section: "payment-requests"; rows: AdminPaymentRequest[] }
  | { section: "transactions"; rows: AdminTransaction[] };

const sectionTitles: Record<AdminSection, string> = {
  dashboard: "Administrator dashboard",
  users: "Users",
  "payment-requests": "Payment requests",
  transactions: "Transactions",
};

function isAdminSection(value: string): value is AdminSection {
  return (
    value === "dashboard" ||
    value === "users" ||
    value === "payment-requests" ||
    value === "transactions"
  );
}

function getSection(pathname: string): string {
  return pathname.replace(/^\/admin\/?/, "").split("/")[0] || "dashboard";
}

function formatDate(value: string): string {
  const date = new Date(value);
  return Number.isNaN(date.getTime()) ? value : date.toLocaleString();
}

function formatAmount(amount: number, currency: string): string {
  return `${amount.toFixed(2)} ${currency}`;
}

function describeError(error: unknown): string {
  if (error instanceof TypeError) {
    return "Could not reach the admin service. Check that the backend is running and try again.";
  }
  return error instanceof Error
    ? error.message
    : "The admin data could not be loaded. Please try again.";
}

function AdminTable({ data }: { data: AdminData }) {
  if (data.section === "users") {
    return (
      <div className="admin-table-scroll">
        <table aria-label="Users" className="admin-table">
          <thead>
            <tr>
              <th scope="col">Name</th>
              <th scope="col">Email</th>
              <th scope="col">Role</th>
              <th scope="col">Joined</th>
            </tr>
          </thead>
          <tbody>
            {data.rows.map((user) => (
              <tr key={user.id}>
                <td>{user.name}</td>
                <td>{user.email}</td>
                <td>{user.role.replaceAll("_", " ")}</td>
                <td>{formatDate(user.createdAt)}</td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
    );
  }

  if (data.section === "payment-requests") {
    return (
      <div className="admin-table-scroll">
        <table aria-label="Payment requests" className="admin-table">
          <thead>
            <tr>
              <th scope="col">Request</th>
              <th scope="col">Customer</th>
              <th scope="col">Business owner</th>
              <th scope="col">Amount</th>
              <th scope="col">Commission handling</th>
              <th scope="col">Status</th>
              <th scope="col">Created</th>
            </tr>
          </thead>
          <tbody>
            {data.rows.map((request) => (
              <tr key={request.id}>
                <td>
                  <strong>#{request.id}</strong>
                  <span className="admin-table-secondary">{request.title}</span>
                </td>
                <td>{request.customerEmail}</td>
                <td>{request.businessOwnerEmail}</td>
                <td>{formatAmount(request.amount, request.currency)}</td>
                <td>{request.commissionMode === "ADD_TO_CUSTOMER" ? "Added to customer" : "Deducted from payout"}</td>
                <td>{request.status}</td>
                <td>{formatDate(request.createdAt)}</td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
    );
  }

  return (
    <div className="admin-table-scroll">
      <table aria-label="Transactions" className="admin-table">
        <thead>
          <tr>
            <th scope="col">Transaction</th>
            <th scope="col">Payment request</th>
            <th scope="col">Customer</th>
            <th scope="col">Business owner</th>
            <th scope="col">Amount</th>
            <th scope="col">Commission</th>
            <th scope="col">Customer charged</th>
            <th scope="col">Owner payout</th>
            <th scope="col">Status</th>
            <th scope="col">Method</th>
            <th scope="col">Created</th>
          </tr>
        </thead>
        <tbody>
          {data.rows.map((transaction) => (
            <tr key={transaction.id}>
              <td>#{transaction.id}</td>
              <td>#{transaction.paymentRequestId}</td>
              <td>{transaction.customerEmail}</td>
              <td>{transaction.businessOwnerEmail}</td>
              <td>{formatAmount(transaction.amount, transaction.currency)}</td>
              <td>{formatAmount(transaction.commissionAmount, transaction.currency)}</td>
              <td>{formatAmount(transaction.customerChargeAmount, transaction.currency)}</td>
              <td>{formatAmount(transaction.ownerPayoutAmount, transaction.currency)}</td>
              <td>{transaction.status}</td>
              <td>{transaction.paymentMethod ?? "—"}</td>
              <td>{formatDate(transaction.createdAt)}</td>
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  );
}

function AdminDashboardPage() {
  const { logout, session } = useAuth();
  const { pathname } = useLocation();
  const sectionName = getSection(pathname);
  const isValidSection = isAdminSection(sectionName);
  const section: AdminSection = isValidSection ? sectionName : "dashboard";
  const [data, setData] = useState<AdminData | null>(null);
  const [isLoading, setIsLoading] = useState(section !== "dashboard");
  const [error, setError] = useState("");
  const [retryCount, setRetryCount] = useState(0);
  const currentData = data?.section === section ? data : null;
  const showLoading =
    section !== "dashboard" && (isLoading || (!currentData && !error));

  useEffect(() => {
    let active = true;

    setData(null);
    setError("");
    if (section === "dashboard") {
      setIsLoading(false);
      return () => {
        active = false;
      };
    }

    setIsLoading(true);
    const request =
      section === "users"
        ? getAdminUsers().then((rows) => ({ section: "users" as const, rows }))
        : section === "payment-requests"
          ? getAdminPaymentRequests().then((rows) => ({
              section: "payment-requests" as const,
              rows,
            }))
          : getAdminTransactions().then((rows) => ({
              section: "transactions" as const,
              rows,
            }));

    request
      .then((result) => {
        if (active) {
          setData(result);
        }
      })
      .catch((requestError: unknown) => {
        if (active) {
          setError(describeError(requestError));
        }
      })
      .finally(() => {
        if (active) {
          setIsLoading(false);
        }
      });

    return () => {
      active = false;
    };
  }, [retryCount, section]);

  if (!isValidSection) {
    return <Navigate replace to="/admin/dashboard" />;
  }

  return (
    <div className="dashboard-page">
      <header className="dashboard-header">
        <BrandMark />
        <nav aria-label="Administrator menu" className="dashboard-nav">
          <NavLink
            className={({ isActive }) =>
              `dashboard-nav-link${isActive ? " dashboard-nav-link-active" : ""}`
            }
            end
            to="/admin/dashboard"
          >
            Dashboard
          </NavLink>
          <NavLink
            className={({ isActive }) =>
              `dashboard-nav-link${isActive ? " dashboard-nav-link-active" : ""}`
            }
            to="/admin/users"
          >
            Users
          </NavLink>
          <NavLink
            className={({ isActive }) =>
              `dashboard-nav-link${isActive ? " dashboard-nav-link-active" : ""}`
            }
            to="/admin/payment-requests"
          >
            Payment requests
          </NavLink>
          <NavLink
            className={({ isActive }) =>
              `dashboard-nav-link${isActive ? " dashboard-nav-link-active" : ""}`
            }
            to="/admin/transactions"
          >
            Transactions
          </NavLink>
        </nav>
        <div className="dashboard-header-actions">
          <span className="dashboard-account-role">
            {session?.email ?? "Administrator"}
          </span>
          <button className="secondary-button" onClick={logout} type="button">
            Sign out
          </button>
        </div>
      </header>

      <main className="admin-main">
        <section aria-labelledby="admin-title" className="dashboard-welcome">
          <div>
            <span className="dashboard-eyebrow">DealShield administration</span>
            <h1 id="admin-title">{sectionTitles[section]}</h1>
            <p>
              Review platform users and payment activity. These admin views do
              not change user accounts or transaction states.
            </p>
          </div>
          <span aria-hidden="true" className="dashboard-welcome-mark">
            DS
          </span>
        </section>

        {section === "dashboard" ? (
          <section aria-label="Admin sections" className="admin-overview-grid">
            <Link className="admin-overview-card" to="/admin/users">
              <span className="eyebrow">Accounts</span>
              <h2>Review users</h2>
              <p>View customer, business-owner, and admin accounts.</p>
            </Link>
            <Link className="admin-overview-card" to="/admin/payment-requests">
              <span className="eyebrow">Requests</span>
              <h2>Payment requests</h2>
              <p>Inspect request status, participants, and amounts.</p>
            </Link>
            <Link className="admin-overview-card" to="/admin/transactions">
              <span className="eyebrow">Payments</span>
              <h2>Transactions</h2>
              <p>Review transaction outcomes and associated requests.</p>
            </Link>
          </section>
        ) : (
          <section aria-label={sectionTitles[section]} className="dashboard-card">
            <div className="dashboard-card-heading">
              <div>
                <span className="eyebrow">Read-only oversight</span>
                <h2>{sectionTitles[section]}</h2>
              </div>
            </div>

            {showLoading && (
              <p aria-live="polite" className="dashboard-loading" role="status">
                Loading {sectionTitles[section].toLowerCase()}…
              </p>
            )}

            {!showLoading && error && (
              <div className="dashboard-error-state">
                <p className="form-notice form-notice-error" role="alert">
                  {error}
                </p>
                <button
                  className="secondary-button"
                  onClick={() => setRetryCount((count) => count + 1)}
                  type="button"
                >
                  Try again
                </button>
              </div>
            )}

            {!showLoading &&
              !error &&
              currentData &&
              currentData.rows.length === 0 && (
              <p className="dashboard-loading">No records found.</p>
            )}

            {!showLoading &&
              !error &&
              currentData &&
              currentData.rows.length > 0 && (
              <AdminTable data={currentData} />
            )}
          </section>
        )}
      </main>
      <footer className="dashboard-footer">
        <span>© {new Date().getFullYear()} DealShield</span>
        <span>Administrator access is protected</span>
      </footer>
    </div>
  );
}

export default AdminDashboardPage;
