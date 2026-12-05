import { authenticatedFetch } from "./auth";

export type ChatParticipantRole = "CUSTOMER" | "BUSINESS_OWNER";

export type ChatMessage = {
  id: number;
  paymentRequestId: number;
  senderId: number;
  senderName: string;
  senderRole: ChatParticipantRole;
  content: string;
  createdAt: string;
};

export class ChatApiError extends Error {
  constructor(
    message: string,
    readonly status: number,
  ) {
    super(message);
    this.name = "ChatApiError";
  }
}

function isObjectRecord(value: unknown): value is Record<string, unknown> {
  return typeof value === "object" && value !== null;
}

function isChatMessage(value: unknown): value is ChatMessage {
  return (
    isObjectRecord(value) &&
    typeof value.id === "number" &&
    typeof value.paymentRequestId === "number" &&
    typeof value.senderId === "number" &&
    typeof value.senderName === "string" &&
    (value.senderRole === "CUSTOMER" || value.senderRole === "BUSINESS_OWNER") &&
    typeof value.content === "string" &&
    typeof value.createdAt === "string"
  );
}

async function requestMessages(
  requestId: number,
  content?: string,
): Promise<ChatMessage[] | ChatMessage> {
  const response = await authenticatedFetch(
    `/api/payment-requests/${requestId}/messages`,
    content === undefined
      ? {}
      : {
          method: "POST",
          headers: { "Content-Type": "application/json" },
          body: JSON.stringify({ content }),
        },
  );
  const text = await response.text();
  let body: unknown;
  if (text) {
    try {
      body = JSON.parse(text);
    } catch {
      body = text;
    }
  }

  if (!response.ok) {
    const message = isObjectRecord(body) && typeof body.detail === "string"
      ? body.detail
      : `Chat request failed (${response.status}).`;
    throw new ChatApiError(message, response.status);
  }

  if (content === undefined) {
    if (Array.isArray(body) && body.every(isChatMessage)) {
      return body;
    }
  } else if (isChatMessage(body)) {
    return body;
  }

  throw new ChatApiError("The server returned an unexpected chat response.", response.status);
}

export async function getChatMessages(requestId: number): Promise<ChatMessage[]> {
  const response = await requestMessages(requestId);
  if (!Array.isArray(response)) {
    throw new ChatApiError("The server returned an unexpected chat response.", 200);
  }
  return response;
}

export async function sendChatMessage(
  requestId: number,
  content: string,
): Promise<ChatMessage> {
  const response = await requestMessages(requestId, content);
  if (Array.isArray(response)) {
    throw new ChatApiError("The server returned an unexpected chat response.", 201);
  }
  return response;
}
