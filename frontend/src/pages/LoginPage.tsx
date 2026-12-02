import { useState, type FormEvent } from "react";
import { useNavigate } from "react-router-dom";
import { LoginApiError } from "../api/auth";
import { useAuth } from "../auth/AuthContext";
import FormField from "../components/FormField";
import { dashboardPath } from "../components/RequireRole";
import AuthLayout from "../layouts/AuthLayout";

function LoginPage() {
  const [notice, setNotice] = useState("");
  const [fieldErrors, setFieldErrors] = useState<Record<string, string>>({});
  const [isSubmitting, setIsSubmitting] = useState(false);
  const { signIn } = useAuth();
  const navigate = useNavigate();

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (isSubmitting) {
      return;
    }

    const formData = new FormData(event.currentTarget);
    const email = String(formData.get("email") ?? "").trim();
    const password = String(formData.get("password") ?? "");
    setNotice("");
    setFieldErrors({});
    setIsSubmitting(true);

    try {
      const session = await signIn({ email, password });
      navigate(dashboardPath(session.role), { replace: true });
    } catch (error) {
      if (error instanceof LoginApiError) {
        setNotice(error.message);
        setFieldErrors(error.fieldErrors);
      } else if (error instanceof Error) {
        setNotice(error.message);
      } else {
        setNotice("Sign in failed. Please try again.");
      }
    } finally {
      setIsSubmitting(false);
    }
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
          error={fieldErrors.email}
          autoComplete="email"
          label="Email address"
          name="email"
          placeholder="you@example.com"
          required
          type="email"
        />
        <FormField
          error={fieldErrors.password}
          autoComplete="current-password"
          label="Password"
          name="password"
          placeholder="Enter your password"
          required
          type="password"
        />
        {notice && (
          <p
            aria-live="polite"
            className="form-notice form-notice-error"
            role="alert"
          >
            {notice}
          </p>
        )}
        <button className="primary-button" disabled={isSubmitting} type="submit">
          {isSubmitting ? "Signing in..." : "Sign in"}
          {!isSubmitting && <span aria-hidden="true">→</span>}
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
