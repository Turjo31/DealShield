import { authenticatedFetch } from "./auth";

export type PaymentRequestStatus =
  | "PENDING"
  | "ACCEPTED"
  | "DECLINED"
  | "CANCELLED"
  | "ESCROWED"
  | "DELIVERED"
  | "RELEASED"
  | "PAID";

export type PaymentMethod = "BKASH" | "NAGAD" | "VISA" | "MASTERCARD";
export type CommissionMode = "ADD_TO_CUSTOMER" | "DEDUCT_FROM_PAYOUT";

export function calculateCommission(amount: number): number {
  const amountInCents = Math.round(amount * 100);
  return Math.round((amountInCents * 4) / 100) / 100;
}

export type PaymentRequest = {
  id: number;
  businessOwnerId: number;
  businessOwnerName: string;
  businessOwnerEmail: string;
  customerId: number | null;
  customerEmail: string;
  title: string;
  description: string | null;
  amount: number;
  currency: string;
  commissionMode: CommissionMode;
  status: PaymentRequestStatus;
  createdAt: string;
  updatedAt: string;
};

export type Transaction = {
  id: number;
  paymentRequestId: number;
  amount: number;
  commissionAmount: number;
  customerChargeAmount: number;
  commissionMode: CommissionMode;
  currency: string;
  paymentMethod: PaymentMethod | null;
  providerReference: string | null;
  simulated: boolean;
  status: "CREATED" | "PROCESSING" | "SUCCEEDED" | "RELEASED" | "FAILED" | "CANCELLED";
  createdAt: string;
  updatedAt: string;
};

export class CommerceApiError extends Error {
  constructor(
    message: string,
    readonly status: number,
  ) {
    super(message);
    this.name = "CommerceApiError";
  }
}

function isObjectRecord(value: unknown): value is Record<string, unknown> {
  return typeof value === "object" && value !== null;
}

function isPaymentRequestStatus(value: unknown): value is PaymentRequestStatus {
  return (
    value === "PENDING" ||
    value === "ACCEPTED" ||
    value === "DECLINED" ||
    value === "CANCELLED" ||
    value === "ESCROWED" ||
    value === "DELIVERED" ||
    value === "RELEASED" ||
    value === "PAID"
  );
}

function isCommissionMode(value: unknown): value is CommissionMode {
  return value === "ADD_TO_CUSTOMER" || value === "DEDUCT_FROM_PAYOUT";
}

function isPaymentRequest(value: unknown): value is PaymentRequest {
  if (!isObjectRecord(value)) {
    return false;
  }
  return (
    typeof value.id === "number" &&
    typeof value.businessOwnerId === "number" &&
    typeof value.businessOwnerName === "string" &&
    typeof value.businessOwnerEmail === "string" &&
    (typeof value.customerId === "number" || value.customerId === null) &&
    typeof value.customerEmail === "string" &&
    typeof value.title === "string" &&
    (typeof value.description === "string" || value.description === null) &&
    typeof value.amount === "number" &&
    typeof value.currency === "string" &&
    isCommissionMode(value.commissionMode) &&
    isPaymentRequestStatus(value.status) &&
    typeof value.createdAt === "string" &&
    typeof value.updatedAt === "string"
  );
}

function isTransaction(value: unknown): value is Transaction {
  if (!isObjectRecord(value)) {
    return false;
  }
  const paymentMethod =
    value.paymentMethod === "BKASH" ||
    value.paymentMethod === "NAGAD" ||
    value.paymentMethod === "VISA" ||
    value.paymentMethod === "MASTERCARD" ||
    value.paymentMethod === null;
  return (
    typeof value.id === "number" &&
    typeof value.paymentRequestId === "number" &&
    typeof value.amount === "number" &&
    typeof value.commissionAmount === "number" &&
    typeof value.customerChargeAmount === "number" &&
    isCommissionMode(value.commissionMode) &&
    typeof value.currency === "string" &&
    paymentMethod &&
    (typeof value.providerReference === "string" ||
      value.providerReference === null) &&
    typeof value.simulated === "boolean" &&
    (value.status === "CREATED" ||
      value.status === "PROCESSING" ||
      value.status === "SUCCEEDED" ||
      value.status === "RELEASED" ||
      value.status === "FAILED" ||
      value.status === "CANCELLED") &&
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

async function requestJson<T>(
  path: string,
  init: RequestInit,
  isExpected: (value: unknown) => value is T,
): Promise<T> {
  const headers = new Headers(init.headers);
  headers.set("Accept", "application/json");
  const response = await authenticatedFetch(path, {
    ...init,
    headers,
  });
  const body = await readResponseBody(response);
  if (!response.ok) {
    throw new CommerceApiError(
      getErrorMessage(body, `Request failed (${response.status}).`),
      response.status,
    );
  }
  if (!isExpected(body)) {
    throw new CommerceApiError(
      "The server returned an unexpected response.",
      response.status,
    );
  }
  return body;
}

async function requestList<T>(
  path: string,
  isItem: (value: unknown) => value is T,
): Promise<T[]> {
  return requestJson(path, {}, (value): value is T[] =>
    Array.isArray(value) && value.every(isItem),
  );
}

export function getReceivedPaymentRequests(): Promise<PaymentRequest[]> {
  return requestList("/api/payment-requests/received", isPaymentRequest);
}

export function getSentPaymentRequests(): Promise<PaymentRequest[]> {
  return requestList("/api/payment-requests/sent", isPaymentRequest);
}

export function createPaymentRequest(input: {
  customerEmail: string;
  title: string;
  description: string;
  amount: number;
  currency: string;
  commissionMode: CommissionMode;
}): Promise<PaymentRequest> {
  return requestJson(
    "/api/payment-requests",
    {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify(input),
    },
    isPaymentRequest,
  );
}

function updatePaymentRequest(
  requestId: number,
  action: "accept" | "decline" | "cancel" | "deliver",
): Promise<PaymentRequest> {
  return requestJson(
    `/api/payment-requests/${requestId}/${action}`,
    { method: "POST" },
    isPaymentRequest,
  );
}

export const acceptPaymentRequest = (requestId: number) =>
  updatePaymentRequest(requestId, "accept");

export const declinePaymentRequest = (requestId: number) =>
  updatePaymentRequest(requestId, "decline");

export const cancelPaymentRequest = (requestId: number) =>
  updatePaymentRequest(requestId, "cancel");

export const markPaymentRequestDelivered = (requestId: number) =>
  updatePaymentRequest(requestId, "deliver");

export function createSandboxTransaction(
  requestId: number,
  paymentMethod: PaymentMethod,
): Promise<Transaction> {
  return requestJson(
    `/api/payment-requests/${requestId}/transactions`,
    {
      method: "POST",
      headers: {
        "Content-Type": "application/json",
        "Idempotency-Key": crypto.randomUUID(),
      },
      body: JSON.stringify({
        paymentMethod,
        sandboxToken: `sandbox_test_${crypto.randomUUID()}`,
      }),
    },
    isTransaction,
  );
}

export function releasePaymentRequest(requestId: number): Promise<Transaction> {
  return requestJson(
    `/api/payment-requests/${requestId}/release`,
    { method: "POST" },
    isTransaction,
  );
}

export function getCustomerTransactions(): Promise<Transaction[]> {
  return requestList("/api/transactions", isTransaction);
}
