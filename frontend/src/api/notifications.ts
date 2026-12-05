import { authenticatedFetch } from "./auth";

export type NotificationType =
  | "PAYMENT_REQUEST_RECEIVED"
  | "PAYMENT_REQUEST_ACCEPTED"
  | "PAYMENT_REQUEST_DECLINED";

export type UserNotification = {
  id: number;
  type: NotificationType;
  title: string;
  message: string;
  paymentRequestId: number;
  createdAt: string;
  readAt: string | null;
};

export type NotificationList = {
  notifications: UserNotification[];
  unreadCount: number;
};

export class NotificationApiError extends Error {
  constructor(
    message: string,
    readonly status: number,
  ) {
    super(message);
    this.name = "NotificationApiError";
  }
}

function isObjectRecord(value: unknown): value is Record<string, unknown> {
  return typeof value === "object" && value !== null;
}

function isNotificationType(value: unknown): value is NotificationType {
  return (
    value === "PAYMENT_REQUEST_RECEIVED" ||
    value === "PAYMENT_REQUEST_ACCEPTED" ||
    value === "PAYMENT_REQUEST_DECLINED"
  );
}

function isUserNotification(value: unknown): value is UserNotification {
  if (!isObjectRecord(value)) {
    return false;
  }
  return (
    typeof value.id === "number" &&
    Number.isSafeInteger(value.id) &&
    isNotificationType(value.type) &&
    typeof value.title === "string" &&
    typeof value.message === "string" &&
    typeof value.paymentRequestId === "number" &&
    Number.isSafeInteger(value.paymentRequestId) &&
    typeof value.createdAt === "string" &&
    (typeof value.readAt === "string" || value.readAt === null)
  );
}

function isNotificationList(value: unknown): value is NotificationList {
  return (
    isObjectRecord(value) &&
    Array.isArray(value.notifications) &&
    value.notifications.every(isUserNotification) &&
    typeof value.unreadCount === "number" &&
    Number.isSafeInteger(value.unreadCount) &&
    value.unreadCount >= 0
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
  if (isObjectRecord(body) && typeof body.detail === "string" && body.detail.trim()) {
    return body.detail;
  }
  return fallback;
}

async function requestJson<T>(
  path: string,
  init: RequestInit,
  isExpected: (value: unknown) => value is T,
): Promise<T> {
  const headers = new Headers(init.headers);
  headers.set("Accept", "application/json");
  const response = await authenticatedFetch(path, { ...init, headers });
  const body = await readResponseBody(response);
  if (!response.ok) {
    throw new NotificationApiError(
      getErrorMessage(body, `Notification request failed (${response.status}).`),
      response.status,
    );
  }
  if (!isExpected(body)) {
    throw new NotificationApiError(
      "The server returned an unexpected notification response.",
      response.status,
    );
  }
  return body;
}

export function getNotifications(): Promise<NotificationList> {
  return requestJson("/api/notifications", {}, isNotificationList);
}

export function markNotificationRead(id: number): Promise<UserNotification> {
  return requestJson(
    `/api/notifications/${id}/read`,
    { method: "POST" },
    isUserNotification,
  );
}

export async function markAllNotificationsRead(): Promise<void> {
  const response = await authenticatedFetch("/api/notifications/read-all", {
    method: "POST",
    headers: { Accept: "application/json" },
  });
  if (!response.ok) {
    const body = await readResponseBody(response);
    throw new NotificationApiError(
      getErrorMessage(body, `Notification request failed (${response.status}).`),
      response.status,
    );
  }
}
