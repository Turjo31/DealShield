import { authenticatedFetch } from "./auth";
import type { CommissionMode } from "./commerce";

export type AdminUser = {
  id: number;
  name: string;
  email: string;
  role: "CUSTOMER" | "BUSINESS_OWNER" | "ADMIN";
  createdAt: string;
};

export type AdminPaymentRequest = {
  id: number;
  title: string;
  description: string | null;
  amount: number;
  currency: string;
  commissionMode: CommissionMode;
  status: string;
  businessOwnerId: number;
  businessOwnerName: string;
  businessOwnerEmail: string;
  customerId: number | null;
  customerName: string | null;
  customerEmail: string;
  createdAt: string;
  updatedAt: string;
};

export type AdminTransaction = {
  id: number;
  paymentRequestId: number;
  amount: number;
  commissionAmount: number;
  customerChargeAmount: number;
  ownerPayoutAmount: number;
  commissionMode: CommissionMode;
  currency: string;
  paymentMethod: string | null;
  status: string;
  simulated: boolean;
  customerId: number;
  customerEmail: string;
  businessOwnerId: number;
  businessOwnerEmail: string;
  createdAt: string;
  updatedAt: string;
};

export class AdminApiError extends Error {
  constructor(
    message: string,
    readonly status: number,
  ) {
    super(message);
    this.name = "AdminApiError";
  }
}

function isObjectRecord(value: unknown): value is Record<string, unknown> {
  return typeof value === "object" && value !== null;
}

function isNumber(value: unknown): value is number {
  return typeof value === "number" && Number.isFinite(value);
}

function isCommissionMode(value: unknown): value is CommissionMode {
  return value === "ADD_TO_CUSTOMER" || value === "DEDUCT_FROM_PAYOUT";
}

function isAdminUser(value: unknown): value is AdminUser {
  return (
    isObjectRecord(value) &&
    isNumber(value.id) &&
    typeof value.name === "string" &&
    typeof value.email === "string" &&
    (value.role === "CUSTOMER" ||
      value.role === "BUSINESS_OWNER" ||
      value.role === "ADMIN") &&
    typeof value.createdAt === "string"
  );
}

function isAdminPaymentRequest(value: unknown): value is AdminPaymentRequest {
  return (
    isObjectRecord(value) &&
    isNumber(value.id) &&
    typeof value.title === "string" &&
    (typeof value.description === "string" || value.description === null) &&
    isNumber(value.amount) &&
    typeof value.currency === "string" &&
    isCommissionMode(value.commissionMode) &&
    typeof value.status === "string" &&
    isNumber(value.businessOwnerId) &&
    typeof value.businessOwnerName === "string" &&
    typeof value.businessOwnerEmail === "string" &&
    (isNumber(value.customerId) || value.customerId === null) &&
    (typeof value.customerName === "string" || value.customerName === null) &&
    typeof value.customerEmail === "string" &&
    typeof value.createdAt === "string" &&
    typeof value.updatedAt === "string"
  );
}

function isAdminTransaction(value: unknown): value is AdminTransaction {
  return (
    isObjectRecord(value) &&
    isNumber(value.id) &&
    isNumber(value.paymentRequestId) &&
    isNumber(value.amount) &&
    isNumber(value.commissionAmount) &&
    isNumber(value.customerChargeAmount) &&
    isNumber(value.ownerPayoutAmount) &&
    isCommissionMode(value.commissionMode) &&
    typeof value.currency === "string" &&
    (typeof value.paymentMethod === "string" || value.paymentMethod === null) &&
    typeof value.status === "string" &&
    typeof value.simulated === "boolean" &&
    isNumber(value.customerId) &&
    typeof value.customerEmail === "string" &&
    isNumber(value.businessOwnerId) &&
    typeof value.businessOwnerEmail === "string" &&
    typeof value.createdAt === "string" &&
    typeof value.updatedAt === "string"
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

  return fallback;
}

async function getList<T>(
  path: string,
  isItem: (value: unknown) => value is T,
): Promise<T[]> {
  const response = await authenticatedFetch(path, {
    headers: { Accept: "application/json" },
  });
  const body = await readResponseBody(response);

  if (!response.ok) {
    throw new AdminApiError(
      getErrorMessage(body, `Admin request failed (${response.status}).`),
      response.status,
    );
  }
  if (!Array.isArray(body) || !body.every(isItem)) {
    throw new AdminApiError(
      "The server returned an unexpected admin response.",
      response.status,
    );
  }

  return body;
}

export function getAdminUsers(): Promise<AdminUser[]> {
  return getList("/api/admin/users", isAdminUser);
}

export function getAdminPaymentRequests(): Promise<AdminPaymentRequest[]> {
  return getList("/api/admin/payment-requests", isAdminPaymentRequest);
}

export function getAdminTransactions(): Promise<AdminTransaction[]> {
  return getList("/api/admin/transactions", isAdminTransaction);
}
