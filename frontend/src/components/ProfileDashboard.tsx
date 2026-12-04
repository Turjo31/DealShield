import { useEffect, useState, type FormEvent } from "react";
import {
  getProfile,
  updateProfile,
  type ProfileRole,
  type UserProfile,
} from "../api/profile";
import { useAuth } from "../auth/AuthContext";
import BrandMark from "./BrandMark";
import FormField from "./FormField";

type ProfileDashboardProps = {
  role: ProfileRole;
};

function describeError(error: unknown): string {
  if (error instanceof TypeError) {
    return "Could not reach the profile service. Check that the backend is running and try again.";
  }
  return error instanceof Error
    ? error.message
    : "The profile could not be loaded. Please try again.";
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
  const { logout } = useAuth();
  const [profile, setProfile] = useState<UserProfile | null>(null);
  const [name, setName] = useState("");
  const [isLoading, setIsLoading] = useState(true);
  const [loadError, setLoadError] = useState("");
  const [retryCount, setRetryCount] = useState(0);
  const [isEditing, setIsEditing] = useState(false);
  const [isSaving, setIsSaving] = useState(false);
  const [nameError, setNameError] = useState("");
  const [saveError, setSaveError] = useState("");
  const [successMessage, setSuccessMessage] = useState("");

  const roleLabel = role === "CUSTOMER" ? "Customer" : "Business owner";
  const dashboardTitle =
    role === "CUSTOMER" ? "Customer dashboard" : "Business owner dashboard";

  useEffect(() => {
    let active = true;

    setIsLoading(true);
    setLoadError("");
    getProfile(role)
      .then((result) => {
        if (active) {
          setProfile(result);
          setName(result.name);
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

  async function handleSave(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (isSaving) {
      return;
    }

    const updatedName = name.trim();
    if (!updatedName) {
      setNameError("Enter your full name.");
      return;
    }
    if (updatedName.length > 255) {
      setNameError("Name must not exceed 255 characters.");
      return;
    }

    setNameError("");
    setSaveError("");
    setSuccessMessage("");
    setIsSaving(true);
    try {
      const updatedProfile = await updateProfile(role, updatedName);
      setProfile(updatedProfile);
      setName(updatedProfile.name);
      setIsEditing(false);
      setSuccessMessage("Your profile was saved.");
    } catch (error) {
      setSaveError(describeError(error));
    } finally {
      setIsSaving(false);
    }
  }

  function cancelEditing() {
    setName(profile?.name ?? "");
    setNameError("");
    setSaveError("");
    setSuccessMessage("");
    setIsEditing(false);
  }

  return (
    <div className="dashboard-page">
      <header className="dashboard-header">
        <BrandMark />
        <nav aria-label={`${roleLabel} menu`} className="dashboard-nav">
          <a className="dashboard-nav-link" href="#dashboard-title">
            Dashboard
          </a>
          <a className="dashboard-nav-link" href="#profile-title">
            Profile
          </a>
        </nav>
        <div className="dashboard-header-actions">
          <span className="dashboard-account-role">{roleLabel} account</span>
          <button className="secondary-button" onClick={logout} type="button">
            Sign out
          </button>
        </div>
      </header>

      <main className="dashboard-main">
        <section aria-labelledby="dashboard-title" className="dashboard-welcome">
          <div>
            <span className="dashboard-eyebrow">Your DealShield workspace</span>
            <h1 id="dashboard-title">
              {profile ? `Welcome back, ${profile.name}` : dashboardTitle}
            </h1>
            <p>
              {role === "CUSTOMER"
                ? "Your trusted space to manage your customer account."
                : "Manage the profile information for your business-owner account."}
            </p>
          </div>
          <span aria-hidden="true" className="dashboard-welcome-mark">
            DS
          </span>
        </section>

        <section aria-labelledby="profile-title" className="dashboard-card">
          <div className="dashboard-card-heading">
            <div>
              <span className="eyebrow">Account details</span>
              <h2 id="profile-title">Your profile</h2>
            </div>
            {profile && !isEditing && (
              <button
                className="secondary-button"
                onClick={() => {
                  setName(profile.name);
                  setSuccessMessage("");
                  setSaveError("");
                  setIsEditing(true);
                }}
                type="button"
              >
                Edit profile
              </button>
            )}
          </div>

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
              {isEditing ? (
                <form className="profile-edit-form" onSubmit={handleSave}>
                  <FormField
                    autoComplete="name"
                    error={nameError}
                    label="Full name"
                    maxLength={255}
                    name="profile-name"
                    onChange={(event) => {
                      setName(event.target.value);
                      setNameError("");
                    }}
                    required
                    value={name}
                  />
                  <div className="dashboard-actions">
                    <button
                      className="primary-button dashboard-save-button"
                      disabled={isSaving}
                      type="submit"
                    >
                      {isSaving ? "Saving…" : "Save changes"}
                    </button>
                    <button
                      className="secondary-button"
                      disabled={isSaving}
                      onClick={cancelEditing}
                      type="button"
                    >
                      Cancel
                    </button>
                  </div>
                  {saveError && (
                    <p className="form-notice form-notice-error" role="alert">
                      {saveError}
                    </p>
                  )}
                </form>
              ) : (
                <dl className="profile-details">
                  <div className="profile-detail">
                    <dt>Full name</dt>
                    <dd>{profile.name}</dd>
                  </div>
                  <div className="profile-detail">
                    <dt>Email address</dt>
                    <dd>{profile.email}</dd>
                  </div>
                  <div className="profile-detail">
                    <dt>Account type</dt>
                    <dd>{roleLabel}</dd>
                  </div>
                  <div className="profile-detail">
                    <dt>Member since</dt>
                    <dd>
                      <time dateTime={profile.createdAt}>
                        {formatCreatedAt(profile.createdAt)}
                      </time>
                    </dd>
                  </div>
                </dl>
              )}
              {successMessage && (
                <p
                  aria-live="polite"
                  className="form-notice form-notice-success"
                  role="status"
                >
                  {successMessage}
                </p>
              )}
            </>
          )}
        </section>
      </main>
      <footer className="dashboard-footer">
        <span>© {new Date().getFullYear()} DealShield</span>
        <span>Account information is protected</span>
      </footer>
    </div>
  );
}

export default ProfileDashboard;
