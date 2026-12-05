import { useCallback, useEffect, useState } from "react";
import {
  acceptPaymentRequest,
  calculateCommission,
  createSandboxTransaction,
  declinePaymentRequest,
  getReceivedPaymentRequests,
  releasePaymentRequest,
  type PaymentMethod,
  type PaymentRequest,
} from "../api/commerce";
import DashboardLayout from "../components/DashboardLayout";
import PaymentRequestChat from "../components/PaymentRequestChat";

function formatAmount(amount: number, currency: string): string {
  return `${amount.toFixed(2)} ${currency}`;
}

function describeError(error: unknown): string {
  if (error instanceof TypeError) {
    return "Could not reach the payment request service. Check that the backend is running.";
  }
  return error instanceof Error ? error.message : "The request could not be completed.";
}

function CustomerPaymentRequestsPage() {
  const [requests, setRequests] = useState<PaymentRequest[]>([]);
  const [isLoading, setIsLoading] = useState(true);
  const [error, setError] = useState("");
  const [actionError, setActionError] = useState("");
  const [message, setMessage] = useState("");
  const [busyRequestId, setBusyRequestId] = useState<number | null>(null);
  const [paymentMethod, setPaymentMethod] = useState<PaymentMethod>("VISA");
  const [openChatRequestId, setOpenChatRequestId] = useState<number | null>(null);

  const refresh = useCallback(async () => {
    setError("");
    try {
      setRequests(await getReceivedPaymentRequests());
    } catch (loadError) {
      setError(describeError(loadError));
    } finally {
      setIsLoading(false);
    }
  }, []);

  useEffect(() => {
    void refresh();
  }, [refresh]);

  async function runAction(
    request: PaymentRequest,
    action: () => Promise<unknown>,
    successMessage: string,
  ) {
    if (busyRequestId !== null) {
      return;
    }
    setBusyRequestId(request.id);
    setActionError("");
    setMessage("");
    try {
      await action();
      setMessage(successMessage);
      await refresh();
    } catch (actionFailure) {
      setActionError(describeError(actionFailure));
    } finally {
      setBusyRequestId(null);
    }
  }

  return (
    <DashboardLayout role="CUSTOMER">
      <main className="dashboard-main workflow-main">
        <section className="dashboard-welcome">
          <div>
            <span className="dashboard-eyebrow">Customer workspace</span>
            <h1>Payment requests</h1>
            <p>Review requests from business owners and manage simulated payments.</p>
          </div>
          <span aria-hidden="true" className="dashboard-welcome-mark">DS</span>
        </section>

        <p className="form-notice workflow-disclaimer">
          DealShield is using a sandbox simulation here. No card is charged and no real
          escrow or payout takes place.
        </p>
        {error && (
          <div className="dashboard-error-state">
            <p className="form-notice form-notice-error" role="alert">{error}</p>
            <button className="secondary-button" onClick={() => void refresh()} type="button">
              Try again
            </button>
          </div>
        )}
        {actionError && <p className="form-notice form-notice-error" role="alert">{actionError}</p>}
        {message && <p className="form-notice form-notice-success" role="status">{message}</p>}
        {isLoading ? (
          <p aria-live="polite" className="dashboard-loading" role="status">Loading requests...</p>
        ) : !error && requests.length === 0 ? (
          <section className="dashboard-card">
            <p className="workflow-empty">No payment requests have been sent to your account.</p>
          </section>
        ) : (
          <div className="workflow-list">
            {requests.map((request) => (
              <section className="dashboard-card workflow-card" key={request.id}>
                <div className="workflow-card-heading">
                  <div>
                    <span className="eyebrow">Request #{request.id}</span>
                    <h2>{request.title}</h2>
                  </div>
                  <span className={`workflow-status workflow-status-${request.status.toLowerCase()}`}>
                    {request.status.replaceAll("_", " ")}
                  </span>
                </div>
                <dl className="workflow-details">
                  <div><dt>From</dt><dd>{request.businessOwnerName} ({request.businessOwnerEmail})</dd></div>
                  <div><dt>Amount</dt><dd>{formatAmount(request.amount, request.currency)}</dd></div>
                  <div><dt>4% commission</dt><dd>{formatAmount(calculateCommission(request.amount), request.currency)}</dd></div>
                  <div>
                    <dt>Commission handling</dt>
                    <dd>{request.commissionMode === "ADD_TO_CUSTOMER" ? "Added to your charge" : "Deducted from the owner's payout"}</dd>
                  </div>
                  <div>
                    <dt>You pay</dt>
                    <dd>{formatAmount(
                      request.commissionMode === "ADD_TO_CUSTOMER"
                        ? request.amount + calculateCommission(request.amount)
                        : request.amount,
                      request.currency,
                    )}</dd>
                  </div>
                  {request.description && <div><dt>Details</dt><dd>{request.description}</dd></div>}
                </dl>
                <div className="workflow-actions">
                  <button
                    aria-controls={`payment-request-chat-${request.id}`}
                    aria-expanded={openChatRequestId === request.id}
                    className="secondary-button"
                    onClick={() => setOpenChatRequestId(
                      openChatRequestId === request.id ? null : request.id,
                    )}
                    type="button"
                  >
                    {openChatRequestId === request.id ? "Close chat" : "Chat with business owner"}
                  </button>
                </div>
                {request.status === "PENDING" && (
                  <div className="workflow-actions">
                    <button
                      className="primary-button"
                      disabled={busyRequestId !== null}
                      onClick={() => void runAction(request, () => acceptPaymentRequest(request.id), "Request accepted.")}
                      type="button"
                    >
                      Accept request
                    </button>
                    <button
                      className="secondary-button"
                      disabled={busyRequestId !== null}
                      onClick={() => void runAction(request, () => declinePaymentRequest(request.id), "Request declined.")}
                      type="button"
                    >
                      Decline
                    </button>
                  </div>
                )}
                {request.status === "ACCEPTED" && (
                  <div className="workflow-actions">
                    <label className="workflow-payment-method">
                      Sandbox method
                      <select
                        onChange={(event) => setPaymentMethod(event.target.value as PaymentMethod)}
                        value={paymentMethod}
                      >
                        <option value="VISA">Visa (simulated)</option>
                        <option value="MASTERCARD">Mastercard (simulated)</option>
                        <option value="BKASH">bKash (simulated)</option>
                        <option value="NAGAD">Nagad (simulated)</option>
                      </select>
                    </label>
                    <button
                      className="primary-button"
                      disabled={busyRequestId !== null}
                      onClick={() => void runAction(
                        request,
                        () => createSandboxTransaction(request.id, paymentMethod),
                        "Sandbox payment simulated. Funds have not moved.",
                      )}
                      type="button"
                    >
                      Simulate escrow funding
                    </button>
                  </div>
                )}
                {request.status === "DELIVERED" && (
                  <div className="workflow-actions">
                    <button
                      className="primary-button"
                      disabled={busyRequestId !== null}
                      onClick={() => void runAction(
                        request,
                        () => releasePaymentRequest(request.id),
                        "Sandbox release recorded. No real payout was made.",
                      )}
                      type="button"
                    >
                      Confirm delivery and simulate release
                    </button>
                  </div>
                )}
                {openChatRequestId === request.id && (
                  <PaymentRequestChat requestId={request.id} viewerRole="CUSTOMER" />
                )}
              </section>
            ))}
          </div>
        )}
      </main>
    </DashboardLayout>
  );
}

export default CustomerPaymentRequestsPage;
