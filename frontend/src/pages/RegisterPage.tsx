import { useRef, useState, type FormEvent } from "react";
import FormField from "../components/FormField";
import {
  register,
  RegistrationApiError,
  type RegistrationRole,
} from "../api/auth";
import AuthLayout from "../layouts/AuthLayout";

type RegistrationValues = {
  name: string;
  email: string;
  password: string;
  confirmPassword: string;
  accountType: RegistrationRole | "";
};

type FormErrors = Partial<Record<keyof RegistrationValues, string>>;

const initialValues: RegistrationValues = {
  name: "",
  email: "",
  password: "",
  confirmPassword: "",
  accountType: "",
};

function validate(values: RegistrationValues): FormErrors {
  const errors: FormErrors = {};
  const emailPattern = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;
  const passwordBytes = new TextEncoder().encode(values.password).length;

  if (!values.name.trim()) {
    errors.name = "Enter your full name.";
  }
  if (!emailPattern.test(values.email.trim())) {
    errors.email = "Enter a valid email address.";
  }
  if (values.password.length < 8) {
    errors.password = "Password must be at least 8 characters.";
  } else if (passwordBytes > 72) {
    errors.password = "Password must be no more than 72 UTF-8 bytes.";
  }
  if (values.confirmPassword !== values.password) {
    errors.confirmPassword = "Passwords do not match.";
  }
  if (!values.accountType) {
    errors.accountType = "Choose an account type.";
  }

  return errors;
}

function RegisterPage() {
  const [values, setValues] = useState(initialValues);
  const [errors, setErrors] = useState<FormErrors>({});
  const [serverError, setServerError] = useState("");
  const [successMessage, setSuccessMessage] = useState("");
  const [isSubmitting, setIsSubmitting] = useState(false);
  const submissionInProgress = useRef(false);

  function updateValue<Field extends keyof RegistrationValues>(
    field: Field,
    value: RegistrationValues[Field],
  ) {
    setValues((current) => ({ ...current, [field]: value }));
    setErrors((current) => ({ ...current, [field]: undefined }));
    setServerError("");
    setSuccessMessage("");
  }

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (submissionInProgress.current) {
      return;
    }

    setServerError("");
    setSuccessMessage("");
    const validationErrors = validate(values);
    setErrors(validationErrors);
    if (
      Object.keys(validationErrors).length > 0 ||
      values.accountType === ""
    ) {
      return;
    }

    submissionInProgress.current = true;
    setIsSubmitting(true);

    try {
      await register({
        name: values.name.trim(),
        email: values.email.trim(),
        password: values.password,
        role: values.accountType,
      });
      setSuccessMessage(
        "Registration request received. If you already have an account, sign in instead.",
      );
    } catch (error) {
      if (error instanceof RegistrationApiError) {
        setServerError(error.message);
        setErrors((current) => ({
          ...current,
          name: error.fieldErrors.name,
          email: error.fieldErrors.email,
          password: error.fieldErrors.password,
        }));
      } else if (error instanceof TypeError) {
        setServerError(
          "Unable to reach the registration service. Check your connection and try again.",
        );
      } else {
        setServerError("Registration could not be completed. Please try again.");
      }
    } finally {
      submissionInProgress.current = false;
      setIsSubmitting(false);
    }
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
      <form className="auth-form register-form" noValidate onSubmit={handleSubmit}>
        <FormField
          autoComplete="name"
          error={errors.name}
          label="Full name"
          name="name"
          onChange={(event) => updateValue("name", event.target.value)}
          placeholder="Your full name"
          required
          type="text"
          value={values.name}
        />
        <FormField
          autoComplete="email"
          error={errors.email}
          label="Email address"
          name="email"
          onChange={(event) => updateValue("email", event.target.value)}
          placeholder="you@example.com"
          required
          type="email"
          value={values.email}
        />
        <div className="field-row">
          <FormField
            autoComplete="new-password"
            error={errors.password}
            label="Password"
            name="password"
            onChange={(event) => updateValue("password", event.target.value)}
            placeholder="Create a password"
            required
            type="password"
            value={values.password}
          />
          <FormField
            autoComplete="new-password"
            error={errors.confirmPassword}
            label="Confirm password"
            name="confirmPassword"
            onChange={(event) =>
              updateValue("confirmPassword", event.target.value)
            }
            placeholder="Repeat password"
            required
            type="password"
            value={values.confirmPassword}
          />
        </div>
        <fieldset
          aria-describedby={errors.accountType ? "accountType-error" : undefined}
          className="account-type"
        >
          <legend>Account type</legend>
          <label className="account-option">
            <input
              checked={values.accountType === "CUSTOMER"}
              name="accountType"
              onChange={() => updateValue("accountType", "CUSTOMER")}
              required
              type="radio"
              value="CUSTOMER"
            />
            <span className="radio-indicator" />
            <span className="account-option-copy">
              <strong>Customer</strong>
              <span>Find trusted businesses</span>
            </span>
          </label>
          <label className="account-option">
            <input
              checked={values.accountType === "BUSINESS_OWNER"}
              name="accountType"
              onChange={() => updateValue("accountType", "BUSINESS_OWNER")}
              type="radio"
              value="BUSINESS_OWNER"
            />
            <span className="radio-indicator" />
            <span className="account-option-copy">
              <strong>Business owner</strong>
              <span>Grow with customer trust</span>
            </span>
          </label>
          {errors.accountType && (
            <span className="field-error" id="accountType-error">
              {errors.accountType}
            </span>
          )}
        </fieldset>
        {serverError && (
          <p aria-live="polite" className="form-notice form-notice-error" role="alert">
            {serverError}
          </p>
        )}
        {successMessage && (
          <p aria-live="polite" className="form-notice form-notice-success" role="status">
            {successMessage}
          </p>
        )}
        <button
          aria-busy={isSubmitting}
          className="primary-button"
          disabled={isSubmitting}
          type="submit"
        >
          {isSubmitting ? "Creating account…" : "Create account"}
          {!isSubmitting && <span aria-hidden="true">→</span>}
        </button>
      </form>
    </AuthLayout>
  );
}

export default RegisterPage;
