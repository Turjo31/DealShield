import type { ReactNode } from "react";
import { Link } from "react-router-dom";
import BrandMark from "../components/BrandMark";

type AuthLayoutProps = {
  children: ReactNode;
  eyebrow: string;
  title: string;
  description: string;
  prompt: string;
  linkText: string;
  linkTo: string;
};

function AuthLayout({
  children,
  eyebrow,
  title,
  description,
  prompt,
  linkText,
  linkTo,
}: AuthLayoutProps) {
  return (
    <div className="auth-page">
      <header className="topbar">
        <BrandMark />
        <div className="topbar-note">
          <span className="status-dot" />
          <span>Confidence in every connection</span>
        </div>
      </header>

      <main className="auth-main">
        <section aria-label="DealShield introduction" className="welcome-panel">
          <div className="welcome-orb welcome-orb-one" />
          <div className="welcome-orb welcome-orb-two" />
          <div className="welcome-content">
            <div className="welcome-tag">
              <span className="sparkle" aria-hidden="true">✦</span>
              A smarter way to deal
            </div>
            <h1>Good deals start with <span>good trust.</span></h1>
            <p>
              A safer space for customers and businesses to connect with
              confidence.
            </p>
            <div className="trust-card">
              <div aria-hidden="true" className="trust-symbol">
                <svg fill="none" viewBox="0 0 24 24">
                  <path
                    d="M12 3 19 6v5c0 4.3-2.9 8.1-7 10-4.1-1.9-7-5.7-7-10V6l7-3Z"
                    stroke="currentColor"
                    strokeLinejoin="round"
                    strokeWidth="1.7"
                  />
                  <path
                    d="m9.2 12 1.8 1.8 3.9-4"
                    stroke="currentColor"
                    strokeLinecap="round"
                    strokeLinejoin="round"
                    strokeWidth="1.7"
                  />
                </svg>
              </div>
              <div>
                <strong>Built around trust</strong>
                <span>Designed for safer interactions</span>
              </div>
              <span aria-hidden="true" className="trust-check">✓</span>
            </div>
          </div>
          <div className="panel-footer">
            <span>Thoughtful connections. Better outcomes.</span>
            <span className="panel-footer-mark">DS / 01</span>
          </div>
        </section>

        <section aria-label={title} className="form-panel">
          <div className="form-content">
            <div className="form-heading">
              <span className="eyebrow">{eyebrow}</span>
              <h2>{title}</h2>
              <p>{description}</p>
            </div>
            {children}
            <p className="switch-prompt">
              {prompt} <Link to={linkTo}>{linkText}</Link>
            </p>
          </div>
          <footer className="form-footer">
            <span>© {new Date().getFullYear()} DealShield</span>
            <span>Privacy-minded by design</span>
          </footer>
        </section>
      </main>
      <footer className="mobile-footer">© {new Date().getFullYear()} DealShield</footer>
    </div>
  );
}

export default AuthLayout;
