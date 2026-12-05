import { useEffect, useState, type FormEvent } from "react";
import {
  changePassword,
  getProfile,
  updateProfile,
  type ProfileRole,
  type UserProfile,
} from "../api/profile";
import { getAuthSession, saveAuthSession } from "../auth/session";
import DashboardLayout from "./DashboardLayout";
import FormField from "./FormField";

type ProfileDashboardProps = {
  role: ProfileRole;
};

function describeError(error: unknown): string {
  if (error instanceof TypeError) {
    return "Could not reach the account service. Check that the backend is running and try again.";
  }
  return error instanceof Error
    ? error.message
    : "The request could not be completed. Please try again.";
}

function formatCreatedAt(value: string): string {
  const date = new Date(value);
  return Number.isNaN(date.getTime())
    ? value
    : date.toLocaleDateString(undefined, {
        year: "numeric",
        month: "long",
        day: "numeric",
      });
}

function ProfileDashboard({ role }: ProfileDashboardProps) {
  const [profile, setProfile] = useState<UserProfile | null>(null);
  const [name, setName] = useState("");
  const [email, setEmail] = useState("");
  const [isLoading, setIsLoading] = useState(true);
  const [loadError, setLoadError] = useState("");
  const [retryCount, setRetryCount] = useState(0);
  const [isSavingProfile, setIsSavingProfile] = useState(false);
  const [nameError, setNameError] = useState("");
  const [emailError, setEmailError] = useState("");
  const [profileError, setProfileError] = useState("");
  const [profileSuccess, setProfileSuccess] = useState("");
  const [currentPassword, setCurrentPassword] = useState("");
  const [newPassword, setNewPassword] = useState("");
  const [confirmPassword, setConfirmPassword] = useState("");
  const [passwordError, setPasswordError] = useState("");
  const [passwordSuccess, setPasswordSuccess] = useState("");
  const [isChangingPassword, setIsChangingPassword] = useState(false);

  const roleLabel = role === "CUSTOMER" ? "Customer" : "Business owner";
  const accountTitle =
    role === "CUSTOMER" ? "Customer profile" : "Business owner profile";

  useEffect(() => {
    let active = true;

    setIsLoading(true);
    setLoadError("");
    getProfile(role)
      .then((result) => {
        if (active) {
          setProfile(result);
          setName(result.name);
          setEmail(result.email);
        }
      })
      .catch((error: unknown) => {
        if (active) {
          setLoadError(describeError(error));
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
  }, [role, retryCount]);

  async function handleSaveProfile(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (isSavingProfile) {
      return;
    }

    const updatedName = name.trim();
    const updatedEmail = email.trim();
    setNameError("");
    setEmailError("");
    setProfileError("");
    setProfileSuccess("");

    if (!updatedName) {
      setNameError("Enter your full name.");
      return;
    }
    if (updatedName.length > 255) {
      setNameError("Name must not exceed 255 characters.");
      return;
    }
    if (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(updatedEmail)) {
      setEmailError("Enter a valid email address.");
      return;
    }
    if (updatedEmail.length > 255) {
      setEmailError("Email must not exceed 255 characters.");
      return;
    }

    setIsSavingProfile(true);
    try {
      const updatedProfile = await updateProfile(role, {
        name: updatedName,
        email: updatedEmail,
      });
      setProfile(updatedProfile);
      setName(updatedProfile.name);
      setEmail(updatedProfile.email);
      const session = getAuthSession();
      if (session) {
        saveAuthSession({ ...session, email: updatedProfile.email });
      }
      setProfileSuccess("Your profile details have been saved.");
    } catch (error) {
      setProfileError(describeError(error));
    } finally {
      setIsSavingProfile(false);
    }
  }

  async function handleChangePassword(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (isChangingPassword) {
      return;
    }

    setPasswordError("");
    setPasswordSuccess("");
    if (newPassword.length < 8) {
      setPasswordError("Password must be at least 8 characters.");
      return;
    }
    if (new TextEncoder().encode(newPassword).length > 72) {
      setPasswordError("Password must not exceed 72 UTF-8 bytes.");
      return;
    }
    if (newPassword !== confirmPassword) {
      setPasswordError("The new passwords do not match.");
      return;
    }

    setIsChangingPassword(true);
    try {
      await changePassword(role, currentPassword, newPassword);
      setCurrentPassword("");
      setNewPassword("");
      setConfirmPassword("");
      setPasswordSuccess("Your password has been changed.");
    } catch (error) {
      setPasswordError(describeError(error));
    } finally {
      setIsChangingPassword(false);
    }
  }

  return (
    <DashboardLayout role={role}>
      <main className="dashboard-main profile-page-main">
        <section aria-labelledby="profile-page-title" className="dashboard-welcome profile-welcome">
          <div>
            <span className="dashboard-eyebrow">Account settings</span>
            <h1 id="profile-page-title">Your profile</h1>
            <p>
              Keep your contact details current and protect your account with a
              password you control.
            </p>
          </div>
          <span aria-hidden="true" className="dashboard-welcome-mark">
            {role === "CUSTOMER" ? "CU" : "BO"}
          </span>
        </section>

        {isLoading && (
          <p aria-live="polite" className="dashboard-loading" role="status">
            Loading your profile…
          </p>
        )}

        {!isLoading && loadError && (
          <div className="dashboard-error-state">
            <p className="form-notice form-notice-error" role="alert">
              {loadError}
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

        {!isLoading && !loadError && profile && (
          <>
            <section aria-labelledby="profile-details-title" className="dashboard-card">
              <div className="dashboard-card-heading">
                <div>
                  <span className="eyebrow">{accountTitle}</span>
                  <h2 id="profile-details-title">Personal details</h2>
                </div>
                <span aria-hidden="true" className="profile-card-mark">01</span>
              </div>

              <form className="profile-edit-form profile-edit-grid" onSubmit={handleSaveProfile}>
                <FormField
                  autoComplete="name"
                  error={nameError}
                  label="Full name"
                  maxLength={255}
                  name="profile-name"
                  onChange={(event) => {
                    setName(event.target.value);
                    setNameError("");
                    setProfileError("");
                    setProfileSuccess("");
                  }}
                  required
                  value={name}
                />
                <FormField
                  autoComplete="email"
                  error={emailError}
                  label="Email address"
                  maxLength={255}
                  name="profile-email"
                  onChange={(event) => {
                    setEmail(event.target.value);
                    setEmailError("");
                    setProfileError("");
                    setProfileSuccess("");
                  }}
                  required
                  type="email"
                  value={email}
                />
                <div className="profile-readonly-details">
                  <div>
                    <span>Account type</span>
                    <strong>{roleLabel}</strong>
                  </div>
                  <div>
                    <span>Member since</span>
                    <strong>
                      <time dateTime={profile.createdAt}>
                        {formatCreatedAt(profile.createdAt)}
                      </time>
                    </strong>
                  </div>
                </div>
                <div className="profile-form-footer">
                  <p className="profile-form-note">
                    Account type and join date are kept as account records.
                  </p>
                  <button
                    className="primary-button dashboard-save-button"
                    disabled={isSavingProfile}
                    type="submit"
                  >
                    {isSavingProfile ? "Saving…" : "Save profile"}
                  </button>
                </div>
                {profileError && (
                  <p className="form-notice form-notice-error" role="alert">
                    {profileError}
                  </p>
                )}
                {profileSuccess && (
                  <p aria-live="polite" className="form-notice form-notice-success" role="status">
                    {profileSuccess}
                  </p>
                )}
              </form>
            </section>

            <section aria-labelledby="password-title" className="dashboard-card profile-password-card">
              <div className="dashboard-card-heading">
                <div>
                  <span className="eyebrow">Account security</span>
                  <h2 id="password-title">Change password</h2>
                </div>
                <span aria-hidden="true" className="profile-card-mark">02</span>
              </div>
              <p className="profile-password-intro">
                Confirm your current password before choosing a new one.
              </p>
              <form className="profile-edit-form profile-password-form" onSubmit={handleChangePassword}>
                <FormField
                  autoComplete="current-password"
                  label="Current password"
                  name="current-password"
                  onChange={(event) => {
                    setCurrentPassword(event.target.value);
                    setPasswordError("");
                    setPasswordSuccess("");
                  }}
                  required
                  type="password"
                  value={currentPassword}
                />
                <div className="field-row">
                  <FormField
                    autoComplete="new-password"
                    label="New password"
                    name="new-password"
                    onChange={(event) => {
                      setNewPassword(event.target.value);
                      setPasswordError("");
                      setPasswordSuccess("");
                    }}
                    required
                    type="password"
                    value={newPassword}
                  />
                  <FormField
                    autoComplete="new-password"
                    label="Confirm new password"
                    name="confirm-new-password"
                    onChange={(event) => {
                      setConfirmPassword(event.target.value);
                      setPasswordError("");
                      setPasswordSuccess("");
                    }}
                    required
                    type="password"
                    value={confirmPassword}
                  />
                </div>
                <p className="profile-form-note">
                  Use at least 8 characters and no more than 72 UTF-8 bytes.
                </p>
                {passwordError && (
                  <p className="form-notice form-notice-error" role="alert">
                    {passwordError}
                  </p>
                )}
                {passwordSuccess && (
                  <p aria-live="polite" className="form-notice form-notice-success" role="status">
                    {passwordSuccess}
                  </p>
                )}
                <button
                  className="secondary-button profile-password-button"
                  disabled={isChangingPassword}
                  type="submit"
                >
                  {isChangingPassword ? "Updating…" : "Update password"}
                </button>
              </form>
            </section>
          </>
        )}
      </main>
    </DashboardLayout>
  );
}

export default ProfileDashboard;
