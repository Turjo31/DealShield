import {
  clearAuthSession,
  getAuthSession,
  type AuthRole,
  type AuthSession,
} from "../auth/session";

export type RegistrationRole = "CUSTOMER" | "BUSINESS_OWNER";

export type RegistrationRequest = {
  name: string;
  email: string;
  password: string;
  role: RegistrationRole;
};

export type RegistrationResponse = {
  message: string;
};

export type LoginRequest = {
  email: string;
  password: string;
};

export class AuthApiError extends Error {
  readonly status: number;
  readonly fieldErrors: Record<string, string>;

  constructor(
    message: string,
    status: number,
    fieldErrors: Record<string, string> = {},
  ) {
    super(message);
    this.name = "AuthApiError";
    this.status = status;
    this.fieldErrors = fieldErrors;
  }
}

export class RegistrationApiError extends AuthApiError {
  constructor(
    message: string,
    fieldErrors: Record<string, string> = {},
    status = 0,
  ) {
    super(message, status, fieldErrors);
    this.name = "RegistrationApiError";
  }
}

export class LoginApiError extends AuthApiError {
  constructor(
    message: string,
    status: number,
    fieldErrors: Record<string, string> = {},
  ) {
    super(message, status, fieldErrors);
    this.name = "LoginApiError";
  }
}

const apiBaseUrl = import.meta.env.PROD
  ? (import.meta.env.VITE_API_BASE_URL ?? "").replace(/\/+$/, "")
  : "";

function isObjectRecord(value: unknown): value is Record<string, unknown> {
  return typeof value === "object" && value !== null;
}

function getFieldErrors(errors: unknown): Record<string, string> {
  if (!Array.isArray(errors)) {
    return {};
  }

  return errors.reduce<Record<string, string>>((result, error) => {
    if (typeof error !== "string") {
      return result;
    }

    const separator = error.indexOf(":");
    if (separator < 0) {
      return result;
    }

    const field = error.slice(0, separator).trim();
    const message = error.slice(separator + 1).trim();
    if (field && message) {
      result[field] = message;
    }
    return result;
  }, {});
}

async function readResponseBody(response: Response): Promise<unknown> {
  const responseText = await response.text();
  if (!responseText) {
    return undefined;
  }

  try {
    return JSON.parse(responseText);
  } catch {
    return responseText;
  }
}

function getErrorDetails(
  responseBody: unknown,
  fallback: string,
): { message: string; fieldErrors: Record<string, string> } {
  const problem = isObjectRecord(responseBody) ? responseBody : {};
  const fieldErrors = getFieldErrors(problem.errors);
  const validationMessages = Object.values(fieldErrors);
  const responseText =
    typeof responseBody === "string" && !/<html\b/i.test(responseBody)
      ? responseBody.trim().slice(0, 500)
      : "";
  const detail =
    typeof problem.detail === "string"
      ? problem.detail
      : typeof problem.message === "string"
        ? problem.message
        : typeof problem.title === "string"
          ? problem.title
          : responseText || fallback;

  return {
    message: validationMessages.length > 0 ? validationMessages.join(" ") : detail,
    fieldErrors,
  };
}

export async function register(
  request: RegistrationRequest,
): Promise<RegistrationResponse> {
  const response = await fetch(`${apiBaseUrl}/api/auth/register`, {
    method: "POST",
    headers: {
      "Content-Type": "application/json",
      Accept: "application/json",
    },
    body: JSON.stringify(request),
  });
  const responseBody = await readResponseBody(response);

  if (!response.ok) {
    const error = getErrorDetails(
      responseBody,
      response.status === 409
        ? "Registration could not be completed. If you already have an account, please sign in."
        : `Registration failed (${response.status}).`,
    );
    throw new RegistrationApiError(
      error.message,
      error.fieldErrors,
      response.status,
    );
  }

  if (
    !isObjectRecord(responseBody) ||
    typeof responseBody.message !== "string" ||
    responseBody.message.trim().length === 0
  ) {
    throw new RegistrationApiError(
      "The server returned an unexpected registration response.",
    );
  }

  return { message: responseBody.message };
}

function isAuthRole(value: unknown): value is AuthRole {
  return (
    value === "CUSTOMER" || value === "BUSINESS_OWNER" || value === "ADMIN"
  );
}

function isLoginResponse(value: unknown): value is {
  accessToken: string;
  tokenType: "Bearer";
  userId: number;
  email: string;
  role: AuthRole;
} {
  if (!isObjectRecord(value)) {
    return false;
  }

  return (
    typeof value.accessToken === "string" &&
    value.accessToken.trim().length > 0 &&
    value.tokenType === "Bearer" &&
    typeof value.userId === "number" &&
    Number.isFinite(value.userId) &&
    typeof value.email === "string" &&
    value.email.trim().length > 0 &&
    isAuthRole(value.role)
  );
}

export async function login(request: LoginRequest): Promise<AuthSession> {
  const response = await fetch(`${apiBaseUrl}/api/auth/login`, {
    method: "POST",
    headers: {
      "Content-Type": "application/json",
      Accept: "application/json",
    },
    body: JSON.stringify(request),
  });
  const responseBody = await readResponseBody(response);

  if (!response.ok) {
    const error = getErrorDetails(
      responseBody,
      response.status === 401
        ? "Invalid email or password."
        : `Sign in failed (${response.status}).`,
    );
    throw new LoginApiError(
      error.message,
      response.status,
      error.fieldErrors,
    );
  }

  if (!isLoginResponse(responseBody)) {
    throw new LoginApiError(
      "The server returned an unexpected sign-in response.",
      response.status,
    );
  }

  return {
    accessToken: responseBody.accessToken,
    userId: String(responseBody.userId),
    email: responseBody.email,
    role: responseBody.role,
  };
}

export async function authenticatedFetch(
  path: string,
  init: RequestInit = {},
): Promise<Response> {
  if (!path.startsWith("/api/")) {
    throw new AuthApiError(
      "Authenticated requests must use an /api path.",
      400,
    );
  }

  const session = getAuthSession();
  if (!session) {
    throw new AuthApiError("Please sign in to continue.", 401);
  }

  const headers = new Headers(init.headers);
  headers.set("Authorization", `Bearer ${session.accessToken}`);

  const response = await fetch(`${apiBaseUrl}${path}`, {
    ...init,
    headers,
  });

  if (response.status === 401) {
    clearAuthSession();
  }

  return response;
}
