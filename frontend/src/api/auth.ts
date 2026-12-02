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

type ProblemDetail = {
  detail?: unknown;
  message?: unknown;
  errors?: unknown;
};

export class RegistrationApiError extends Error {
  readonly fieldErrors: Record<string, string>;

  constructor(message: string, fieldErrors: Record<string, string> = {}) {
    super(message);
    this.name = "RegistrationApiError";
    this.fieldErrors = fieldErrors;
  }
}

const apiBaseUrl = import.meta.env.PROD
  ? (import.meta.env.VITE_API_BASE_URL ?? "").replace(/\/+$/, "")
  : "";

function isProblemDetail(value: unknown): value is ProblemDetail {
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
  const responseText = await response.text();

  let responseBody: unknown;
  if (responseText) {
    try {
      responseBody = JSON.parse(responseText);
    } catch {
      responseBody = undefined;
    }
  }

  if (!response.ok) {
    const problem = isProblemDetail(responseBody) ? responseBody : {};
    const detail =
      typeof problem.detail === "string"
        ? problem.detail
        : typeof problem.message === "string"
          ? problem.message
          : `Registration failed (${response.status}).`;

    if (response.status === 409) {
      throw new RegistrationApiError(
        "An account with this email already exists.",
      );
    }

    const fieldErrors = getFieldErrors(problem.errors);
    const validationMessages = Object.values(fieldErrors);
    throw new RegistrationApiError(
      validationMessages.length > 0
        ? validationMessages.join(" ")
        : detail,
      fieldErrors,
    );
  }

  if (
    !isProblemDetail(responseBody) ||
    typeof responseBody.message !== "string"
  ) {
    throw new RegistrationApiError(
      "The server returned an unexpected registration response.",
    );
  }

  return { message: responseBody.message };
}
