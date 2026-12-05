import { Link } from "react-router-dom";
import BrandMark from "../components/BrandMark";

function LandingPage() {
  return (
    <div className="landing-page">
      <header className="landing-header">
        <BrandMark />
        <nav aria-label="Main menu" className="landing-nav">
          <a href="#how-it-works">How it works</a>
          <a href="#built-for">Built for both sides</a>
        </nav>
        <div className="landing-header-actions">
          <Link className="landing-sign-in" to="/login">Sign in</Link>
          <Link className="landing-button landing-button-small" to="/register">
            Get started
            <span aria-hidden="true">→</span>
          </Link>
        </div>
      </header>

      <main>
        <section aria-labelledby="landing-title" className="landing-hero">
          <div className="landing-hero-copy">
            <span className="landing-kicker">
              <span aria-hidden="true" className="landing-kicker-dot" />
              A clearer way to manage payment requests
            </span>
            <h1 id="landing-title">
              Good deals start with <span>good trust.</span>
            </h1>
            <p>
              DealShield helps customers and businesses agree on the details,
              keep track of decisions, and see what happens next.
            </p>
            <div className="landing-hero-actions">
              <Link className="landing-button" to="/register">
                Create your free account
                <span aria-hidden="true">→</span>
              </Link>
              <a className="landing-text-link" href="#how-it-works">
                See how it works
              </a>
            </div>
            <div className="landing-trust-note">
              <span aria-hidden="true" className="landing-check">✓</span>
              Clear updates for both customers and businesses
            </div>
          </div>

          <div aria-label="Example payment request activity" className="landing-preview">
            <div className="landing-preview-orbit landing-preview-orbit-one" />
            <div className="landing-preview-orbit landing-preview-orbit-two" />
            <div className="landing-preview-card">
              <div className="landing-preview-top">
                <span className="landing-preview-mark">DS</span>
                <span className="landing-preview-label">REQUEST OVERVIEW</span>
                <span className="landing-preview-status">In progress</span>
              </div>
              <div className="landing-preview-title">
                <span>Website design</span>
                <span aria-hidden="true" className="landing-preview-menu">•••</span>
              </div>
              <p className="landing-preview-caption">A simple view of each next step</p>
              <div className="landing-preview-progress">
                <span className="landing-progress-done" />
                <span className="landing-progress-done" />
                <span />
              </div>
              <div className="landing-preview-steps">
                <div className="landing-preview-step landing-preview-step-done">
                  <span className="landing-step-check">✓</span>
                  <div><strong>Request sent</strong><small>Business owner</small></div>
                </div>
                <div className="landing-preview-step landing-preview-step-done">
                  <span className="landing-step-check">✓</span>
                  <div><strong>Customer responded</strong><small>Accepted the request</small></div>
                </div>
                <div className="landing-preview-step">
                  <span className="landing-step-number">3</span>
                  <div><strong>Continue together</strong><small>Follow the request status</small></div>
                </div>
              </div>
              <div className="landing-preview-notice">
                <span aria-hidden="true" className="landing-notice-icon">✦</span>
                <span><strong>Stay in the loop</strong><small>Get an update when there is a response</small></span>
              </div>
            </div>
            <div className="landing-preview-footnote">
              <span aria-hidden="true">●</span>
              Example only · no real payments are processed
            </div>
          </div>
        </section>

        <section aria-labelledby="built-for-title" className="landing-benefits" id="built-for">
          <div className="landing-section-heading">
            <span className="landing-section-label">MADE FOR BOTH SIDES</span>
            <h2 id="built-for-title">Everyone knows where things stand.</h2>
          </div>
          <div className="landing-benefit-grid">
            <article className="landing-benefit-card">
              <span aria-hidden="true" className="landing-benefit-icon landing-benefit-icon-blue">01</span>
              <h3>For customers</h3>
              <p>See who sent a request, review it, and accept or decline with a clear record of your choice.</p>
            </article>
            <article className="landing-benefit-card">
              <span aria-hidden="true" className="landing-benefit-icon landing-benefit-icon-green">02</span>
              <h3>For businesses</h3>
              <p>Send requests using a customer’s email and get notified when they respond.</p>
            </article>
            <article className="landing-benefit-card">
              <span aria-hidden="true" className="landing-benefit-icon landing-benefit-icon-purple">03</span>
              <h3>For every step</h3>
              <p>Keep request updates and activity together, so both sides can follow along.</p>
            </article>
          </div>
        </section>

        <section aria-labelledby="how-title" className="landing-how" id="how-it-works">
          <div className="landing-section-heading">
            <span className="landing-section-label">HOW IT WORKS</span>
            <h2 id="how-title">A simple path from request to update.</h2>
            <p>Both sides get a clear view of the same request.</p>
          </div>
          <ol className="landing-steps">
            <li><span>1</span><strong>A business sends a request</strong><p>Share what the request is for and who it is going to.</p></li>
            <li><span>2</span><strong>The customer responds</strong><p>The customer reviews the details and accepts or declines.</p></li>
            <li><span>3</span><strong>Both sides follow along</strong><p>Updates keep everyone informed as the request progresses.</p></li>
          </ol>
          <p className="landing-disclaimer">
            DealShield is a request-tracking demo. Payments are simulated; the
            app does not charge cards, hold funds, or move real money.
          </p>
        </section>

        <section aria-labelledby="landing-cta-title" className="landing-cta">
          <div>
            <span className="landing-section-label">START WITH A CLEAR AGREEMENT</span>
            <h2 id="landing-cta-title">Ready to make the next step clearer?</h2>
          </div>
          <Link className="landing-button landing-button-light" to="/register">
            Create an account <span aria-hidden="true">→</span>
          </Link>
        </section>
      </main>

      <footer className="landing-footer">
        <BrandMark />
        <span>© {new Date().getFullYear()} DealShield</span>
        <span>Simulated payments only</span>
      </footer>
    </div>
  );
}

export default LandingPage;
