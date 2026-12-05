import type { AuthRole } from "../auth/session";
import { authenticatedFetch } from "./auth";

export type ProfileRole = Extract<AuthRole, "CUSTOMER" | "BUSINESS_OWNER">;

export type UserProfile = {
  id: number;
  name: string;
  email: string;
  role: ProfileRole;
  createdAt: string;
};

const profilePaths: Record<ProfileRole, string> = {
  CUSTOMER: "/api/customer/profile",
  BUSINESS_OWNER: "/api/business-owner/profile",
};

export class ProfileApiError extends Error {
  constructor(
    message: string,
    readonly status: number,
  ) {
    super(message);
    this.name = "ProfileApiError";
  }
}

function isObjectRecord(value: unknown): value is Record<string, unknown> {
  return typeof value === "object" && value !== null;
}

function isUserProfile(value: unknown): value is UserProfile {
  if (!isObjectRecord(value)) {
    return false;
  }

  return (
    typeof value.id === "number" &&
    Number.isFinite(value.id) &&
    typeof value.name === "string" &&
    typeof value.email === "string" &&
    (value.role === "CUSTOMER" || value.role === "BUSINESS_OWNER") &&
    typeof value.createdAt === "string"
  );
}

async function readResponseBody(response: Response): Promise<unknown> {
  const text = await response.text();
  if (!text) {
    return undefined;
  }

  try {
    return JSON.parse(text);
  } catch {
    return text;
  }
}

function getErrorMessage(body: unknown, fallback: string): string {
  if (isObjectRecord(body)) {
    if (typeof body.detail === "string" && body.detail.trim()) {
      return body.detail;
    }
    if (typeof body.message === "string" && body.message.trim()) {
      return body.message;
    }
  }

  if (typeof body === "string" && body.trim() && !/<html\b/i.test(body)) {
    return body.trim().slice(0, 500);
  }
  return fallback;
}

async function requestProfile(
  role: ProfileRole,
  method: "GET" | "PUT",
  profile?: Pick<UserProfile, "name" | "email">,
): Promise<UserProfile> {
  const response = await authenticatedFetch(profilePaths[role], {
    method,
    headers: {
      Accept: "application/json",
      ...(method === "PUT" ? { "Content-Type": "application/json" } : {}),
    },
    ...(method === "PUT" ? { body: JSON.stringify(profile) } : {}),
  });
  const body = await readResponseBody(response);

  if (!response.ok) {
    throw new ProfileApiError(
      getErrorMessage(body, `Profile request failed (${response.status}).`),
      response.status,
    );
  }

  if (!isUserProfile(body) || body.role !== role) {
    throw new ProfileApiError(
      "The server returned an unexpected profile response.",
      response.status,
    );
  }

  return body;
}

export function getProfile(role: ProfileRole): Promise<UserProfile> {
  return requestProfile(role, "GET");
}

export function updateProfile(
  role: ProfileRole,
  profile: Pick<UserProfile, "name" | "email">,
): Promise<UserProfile> {
  return requestProfile(role, "PUT", profile);
}

export async function changePassword(
  role: ProfileRole,
  currentPassword: string,
  newPassword: string,
): Promise<void> {
  const response = await authenticatedFetch(`${profilePaths[role]}/password`, {
    method: "PUT",
    headers: {
      Accept: "application/json",
      "Content-Type": "application/json",
    },
    body: JSON.stringify({ currentPassword, newPassword }),
  });
  const body = await readResponseBody(response);

  if (!response.ok) {
    throw new ProfileApiError(
      getErrorMessage(body, `Password change failed (${response.status}).`),
      response.status,
    );
  }

  if (response.status !== 204) {
    throw new ProfileApiError(
      "The server returned an unexpected password-change response.",
      response.status,
    );
  }
}
