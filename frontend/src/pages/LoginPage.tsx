import { useState, type FormEvent } from "react";
import FormField from "../components/FormField";
import AuthLayout from "../layouts/AuthLayout";

function LoginPage() {
  const [notice, setNotice] = useState("");

  function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setNotice("Authentication is not connected yet. No information was sent.");
  }

  return (
    <AuthLayout
      description="Sign in to continue to your DealShield account."
      eyebrow="Welcome back"
      linkText="Create an account"
      linkTo="/register"
      prompt="New to DealShield?"
      title="Sign in"
    >
      <form className="auth-form" onSubmit={handleSubmit}>
        <FormField
          autoComplete="email"
          label="Email address"
          name="email"
          placeholder="you@example.com"
          required
          type="email"
        />
        <FormField
          autoComplete="current-password"
          label="Password"
          name="password"
          placeholder="Enter your password"
          required
          type="password"
        />
        {notice && <p aria-live="polite" className="form-notice">{notice}</p>}
        <button className="primary-button" type="submit">
          Sign in <span aria-hidden="true">→</span>
        </button>
      </form>
      <div className="form-divider"><span>SECURE ACCESS</span></div>
      <p className="form-footnote">
        Your account details stay private and protected.
      </p>
    </AuthLayout>
  );
}

export default LoginPage;
