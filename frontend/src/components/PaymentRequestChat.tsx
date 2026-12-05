import { useCallback, useEffect, useState, type FormEvent } from "react";
import {
  getChatMessages,
  sendChatMessage,
  type ChatMessage,
  type ChatParticipantRole,
} from "../api/chat";

type PaymentRequestChatProps = {
  requestId: number;
  viewerRole: ChatParticipantRole;
};

function mergeMessages(current: ChatMessage[], incoming: ChatMessage[]): ChatMessage[] {
  const messages = new Map(current.map((message) => [message.id, message]));
  for (const message of incoming) {
    messages.set(message.id, message);
  }
  return [...messages.values()].sort((first, second) =>
    first.createdAt.localeCompare(second.createdAt) || first.id - second.id,
  );
}

function describeError(error: unknown): string {
  return error instanceof Error ? error.message : "The chat request could not be completed.";
}

function PaymentRequestChat({ requestId, viewerRole }: PaymentRequestChatProps) {
  const [messages, setMessages] = useState<ChatMessage[]>([]);
  const [content, setContent] = useState("");
  const [isLoading, setIsLoading] = useState(true);
  const [isSending, setIsSending] = useState(false);
  const [error, setError] = useState("");

  const refresh = useCallback(async () => {
    try {
      const receivedMessages = await getChatMessages(requestId);
      setMessages((current) => mergeMessages(current, receivedMessages));
      setError("");
    } catch (loadError) {
      setError(describeError(loadError));
    } finally {
      setIsLoading(false);
    }
  }, [requestId]);

  useEffect(() => {
    void refresh();
    const intervalId = window.setInterval(() => void refresh(), 5000);
    return () => window.clearInterval(intervalId);
  }, [refresh]);

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const messageContent = content.trim();
    if (!messageContent || isSending) {
      return;
    }

    setIsSending(true);
    setError("");
    try {
      const sentMessage = await sendChatMessage(requestId, messageContent);
      setMessages((current) => mergeMessages(current, [sentMessage]));
      setContent("");
    } catch (sendError) {
      setError(describeError(sendError));
    } finally {
      setIsSending(false);
    }
  }

  return (
    <section
      aria-label={`Conversation for payment request ${requestId}`}
      className="payment-chat"
      id={`payment-request-chat-${requestId}`}
    >
      <div className="payment-chat-heading">
        <h3>Chat</h3>
        <p>Messages refresh every 5 seconds.</p>
      </div>
      {error && <p className="form-notice form-notice-error" role="alert">{error}</p>}
      {isLoading ? (
        <p aria-live="polite" className="dashboard-loading" role="status">Loading messages...</p>
      ) : messages.length === 0 ? (
        <p className="payment-chat-empty">No messages yet. Start the conversation.</p>
      ) : (
        <ol aria-live="polite" className="payment-chat-messages">
          {messages.map((message) => {
            const isOwnMessage = message.senderRole === viewerRole;
            return (
              <li
                className={`payment-chat-message${isOwnMessage ? " payment-chat-message-own" : ""}`}
                key={message.id}
              >
                <div className="payment-chat-message-meta">
                  <strong>{isOwnMessage ? "You" : message.senderName}</strong>
                  <time dateTime={message.createdAt}>
                    {new Date(message.createdAt).toLocaleString()}
                  </time>
                </div>
                <p>{message.content}</p>
              </li>
            );
          })}
        </ol>
      )}
      <form className="payment-chat-form" onSubmit={handleSubmit}>
        <label className="workflow-textarea-field" htmlFor={`chat-message-${requestId}`}>
          Message
          <textarea
            id={`chat-message-${requestId}`}
            maxLength={2000}
            onChange={(event) => setContent(event.target.value)}
            required
            rows={2}
            value={content}
          />
        </label>
        <button
          className="primary-button"
          disabled={isSending || !content.trim()}
          type="submit"
        >
          {isSending ? "Sending..." : "Send message"}
        </button>
      </form>
    </section>
  );
}

export default PaymentRequestChat;
