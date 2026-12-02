import { useState, type FormEvent } from "react";
import FormField from "../components/FormField";
import AuthLayout from "../layouts/AuthLayout";

function RegisterPage() {
  const [notice, setNotice] = useState("");

  function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setNotice("Registration is not connected yet. No information was sent.");
  }

  return (
    <AuthLayout
      description="Create an account to get started with DealShield."
      eyebrow="Join DealShield"
      linkText="Sign in"
      linkTo="/login"
      prompt="Already have an account?"
      title="Create your account"
    >
      <form className="auth-form register-form" onSubmit={handleSubmit}>
        <FormField
          autoComplete="name"
          label="Full name"
          name="fullName"
          placeholder="Your full name"
          required
          type="text"
        />
        <FormField
          autoComplete="email"
          label="Email address"
          name="email"
          placeholder="you@example.com"
          required
          type="email"
        />
        <div className="field-row">
          <FormField
            autoComplete="new-password"
            label="Password"
            name="password"
            placeholder="Create a password"
            required
            type="password"
          />
          <FormField
            autoComplete="new-password"
            label="Confirm password"
            name="confirmPassword"
            placeholder="Repeat password"
            required
            type="password"
          />
        </div>
        <fieldset className="account-type">
          <legend>Account type</legend>
          <label className="account-option">
            <input defaultChecked name="accountType" type="radio" value="customer" />
            <span className="radio-indicator" />
            <span className="account-option-copy">
              <strong>Customer</strong>
              <span>Find trusted businesses</span>
            </span>
          </label>
          <label className="account-option">
            <input name="accountType" type="radio" value="business-owner" />
            <span className="radio-indicator" />
            <span className="account-option-copy">
              <strong>Business owner</strong>
              <span>Grow with customer trust</span>
            </span>
          </label>
        </fieldset>
        {notice && <p aria-live="polite" className="form-notice">{notice}</p>}
        <button className="primary-button" type="submit">
          Create account <span aria-hidden="true">→</span>
        </button>
      </form>
    </AuthLayout>
  );
}

export default RegisterPage;
