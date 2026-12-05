import { Link } from "react-router-dom";
import type { ProfileRole } from "../api/profile";
import DashboardLayout from "./DashboardLayout";

type DashboardHomeProps = {
  role: ProfileRole;
};

function DashboardHome({ role }: DashboardHomeProps) {
  const isCustomer = role === "CUSTOMER";

  return (
    <DashboardLayout role={role}>
      <main className="dashboard-main">
        <section aria-labelledby="dashboard-title" className="dashboard-welcome">
          <div>
            <span className="dashboard-eyebrow">
              {isCustomer ? "Customer workspace" : "Business workspace"}
            </span>
            <h1 id="dashboard-title">
              {isCustomer ? "Your requests, all in one place." : "Build trust with every request."}
            </h1>
            <p>
              {isCustomer
                ? "Review payment requests, follow their progress, and keep your account details up to date."
                : "Create clear payment requests and follow each customer response from one place."}
            </p>
          </div>
          <span aria-hidden="true" className="dashboard-welcome-mark">
            DS
          </span>
        </section>

        <section aria-label="Get started" className="dashboard-home-grid">
          {isCustomer ? (
            <>
              <Link className="dashboard-home-card" to="/customer/payment-requests">
                <span aria-hidden="true" className="dashboard-home-icon">01</span>
                <span className="eyebrow">Review and respond</span>
                <h2>Payment requests</h2>
                <p>See who sent each request and choose how to respond.</p>
                <span className="dashboard-home-link">View requests <span aria-hidden="true">→</span></span>
              </Link>
              <Link className="dashboard-home-card" to="/customer/transactions">
                <span aria-hidden="true" className="dashboard-home-icon">02</span>
                <span className="eyebrow">Follow progress</span>
                <h2>Transactions</h2>
                <p>Check the status of payment activity recorded in DealShield.</p>
                <span className="dashboard-home-link">View activity <span aria-hidden="true">→</span></span>
              </Link>
            </>
          ) : (
            <>
              <Link className="dashboard-home-card" to="/business-owner/payment-requests">
                <span aria-hidden="true" className="dashboard-home-icon">01</span>
                <span className="eyebrow">Start a request</span>
                <h2>Send a payment request</h2>
                <p>Share the request details with a customer by email.</p>
                <span className="dashboard-home-link">Create request <span aria-hidden="true">→</span></span>
              </Link>
              <Link
                className="dashboard-home-card"
                to="/business-owner/payment-requests#sent-requests"
              >
                <span aria-hidden="true" className="dashboard-home-icon">02</span>
                <span className="eyebrow">See what is happening</span>
                <h2>Requests sent</h2>
                <p>Review customer responses and the progress of your requests.</p>
                <span className="dashboard-home-link">View sent requests <span aria-hidden="true">→</span></span>
              </Link>
            </>
          )}
          <Link
            className="dashboard-home-card dashboard-home-card-profile"
            to={isCustomer ? "/customer/profile" : "/business-owner/profile"}
          >
            <span aria-hidden="true" className="dashboard-home-icon">03</span>
            <span className="eyebrow">Your account</span>
            <h2>Profile and security</h2>
            <p>Update your name, email address, and password.</p>
            <span className="dashboard-home-link">Manage profile <span aria-hidden="true">→</span></span>
          </Link>
        </section>

        <p className="dashboard-home-note">
          DealShield records simulated payment activity. It does not move real
          money.
        </p>
      </main>
    </DashboardLayout>
  );
}

export default DashboardHome;
