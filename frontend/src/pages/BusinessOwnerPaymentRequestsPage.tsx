import { useCallback, useEffect, useState, type FormEvent } from "react";
import {
  cancelPaymentRequest,
  calculateCommission,
  createPaymentRequest,
  getSentPaymentRequests,
  markPaymentRequestDelivered,
  type CommissionMode,
  type PaymentRequest,
} from "../api/commerce";
import DashboardLayout from "../components/DashboardLayout";
import FormField from "../components/FormField";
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

function BusinessOwnerPaymentRequestsPage() {
  const [requests, setRequests] = useState<PaymentRequest[]>([]);
  const [customerEmail, setCustomerEmail] = useState("");
  const [title, setTitle] = useState("");
  const [description, setDescription] = useState("");
  const [amount, setAmount] = useState("");
  const [currency, setCurrency] = useState("USD");
  const [commissionMode, setCommissionMode] =
    useState<CommissionMode>("DEDUCT_FROM_PAYOUT");
  const [isLoading, setIsLoading] = useState(true);
  const [isSaving, setIsSaving] = useState(false);
  const [busyRequestId, setBusyRequestId] = useState<number | null>(null);
  const [openChatRequestId, setOpenChatRequestId] = useState<number | null>(null);
  const [error, setError] = useState("");
  const [message, setMessage] = useState("");

  const refresh = useCallback(async () => {
    setError("");
    try {
      setRequests(await getSentPaymentRequests());
    } catch (loadError) {
      setError(describeError(loadError));
    } finally {
      setIsLoading(false);
    }
  }, []);

  useEffect(() => {
    void refresh();
  }, [refresh]);

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (isSaving) {
      return;
    }
    setError("");
    setMessage("");
    setIsSaving(true);
    try {
      await createPaymentRequest({
        customerEmail: customerEmail.trim(),
        title: title.trim(),
        description: description.trim(),
        amount: Number(amount),
        currency: currency.trim().toUpperCase(),
        commissionMode,
      });
      setCustomerEmail("");
      setTitle("");
      setDescription("");
      setAmount("");
      setCurrency("USD");
      setCommissionMode("DEDUCT_FROM_PAYOUT");
      setMessage("Payment request created.");
      await refresh();
    } catch (submitError) {
      setError(describeError(submitError));
    } finally {
      setIsSaving(false);
    }
  }

  async function runAction(request: PaymentRequest, action: () => Promise<PaymentRequest>, text: string) {
    if (busyRequestId !== null) {
      return;
    }
    setBusyRequestId(request.id);
    setError("");
    setMessage("");
    try {
      await action();
      setMessage(text);
      await refresh();
    } catch (actionError) {
      setError(describeError(actionError));
    } finally {
      setBusyRequestId(null);
    }
  }

  return (
    <DashboardLayout role="BUSINESS_OWNER">
      <main className="dashboard-main workflow-main">
        <section className="dashboard-welcome">
          <div>
            <span className="dashboard-eyebrow">Business owner workspace</span>
            <h1>Payment requests</h1>
            <p>Send a request to a customer by email and track its delivery lifecycle.</p>
          </div>
          <span aria-hidden="true" className="dashboard-welcome-mark">DS</span>
        </section>
        <p className="form-notice workflow-disclaimer">
          Requests to unregistered email addresses are saved and appear when the recipient
          registers with that address. No email notification is sent. Payment and release
          actions are sandbox simulations only.
        </p>
        {error && <p className="form-notice form-notice-error" role="alert">{error}</p>}
        {message && <p className="form-notice form-notice-success" role="status">{message}</p>}

        <section aria-labelledby="create-request-title" className="dashboard-card">
          <div className="dashboard-card-heading">
            <div><span className="eyebrow">New request</span><h2 id="create-request-title">Send a payment request</h2></div>
          </div>
          <form className="workflow-form" onSubmit={handleSubmit}>
            <FormField
              autoComplete="email"
              label="Customer email"
              name="customer-email"
              onChange={(event) => setCustomerEmail(event.target.value)}
              required
              type="email"
              value={customerEmail}
            />
            <FormField
              label="Request title"
              maxLength={255}
              name="request-title"
              onChange={(event) => setTitle(event.target.value)}
              required
              value={title}
            />
            <label className="workflow-textarea-field" htmlFor="request-description">
              Description
              <textarea
                id="request-description"
                maxLength={2000}
                onChange={(event) => setDescription(event.target.value)}
                rows={3}
                value={description}
              />
            </label>
            <div className="workflow-form-row">
              <FormField
                label="Amount"
                min="0.01"
                name="request-amount"
                onChange={(event) => setAmount(event.target.value)}
                required
                step="0.01"
                type="number"
                value={amount}
              />
              <FormField
                label="Currency code"
                maxLength={3}
                minLength={3}
                name="request-currency"
                onChange={(event) => setCurrency(event.target.value)}
                pattern="[A-Za-z]{3}"
                required
                value={currency}
              />
            </div>
            <label className="workflow-payment-method">
              4% commission
              <select
                onChange={(event) => setCommissionMode(event.target.value as CommissionMode)}
                value={commissionMode}
              >
                <option value="DEDUCT_FROM_PAYOUT">Deduct from my payout</option>
                <option value="ADD_TO_CUSTOMER">Add to customer&apos;s charge</option>
              </select>
            </label>
            <button className="primary-button" disabled={isSaving} type="submit">
              {isSaving ? "Sending..." : "Create payment request"}
            </button>
          </form>
        </section>

        <section aria-labelledby="sent-requests-title" className="dashboard-card workflow-sent-card" id="sent-requests">
          <div className="dashboard-card-heading">
            <div><span className="eyebrow">Request history</span><h2 id="sent-requests-title">Requests sent</h2></div>
          </div>
          {isLoading ? (
            <p aria-live="polite" className="dashboard-loading" role="status">Loading requests...</p>
          ) : requests.length === 0 ? (
            <p className="workflow-empty">You have not sent any payment requests.</p>
          ) : (
            <div className="workflow-list">
              {requests.map((request) => (
                <article className="workflow-request-row" key={request.id}>
                  <div className="workflow-card-heading">
                    <div><span className="eyebrow">Request #{request.id}</span><h3>{request.title}</h3></div>
                    <span className={`workflow-status workflow-status-${request.status.toLowerCase()}`}>{request.status.replaceAll("_", " ")}</span>
                  </div>
                  <dl className="workflow-details">
                    <div><dt>Customer email</dt><dd>{request.customerEmail}</dd></div>
                    <div><dt>Amount</dt><dd>{formatAmount(request.amount, request.currency)}</dd></div>
                    <div><dt>4% commission</dt><dd>{formatAmount(calculateCommission(request.amount), request.currency)}</dd></div>
                    <div>
                      <dt>Commission handling</dt>
                      <dd>{request.commissionMode === "ADD_TO_CUSTOMER" ? "Added to customer charge" : "Deducted from owner payout"}</dd>
                    </div>
                    <div>
                      <dt>Owner payout estimate</dt>
                      <dd>{formatAmount(
                        request.commissionMode === "DEDUCT_FROM_PAYOUT"
                          ? request.amount - calculateCommission(request.amount)
                          : request.amount,
                        request.currency,
                      )}</dd>
                    </div>
                    <div>
                      <dt>Customer charge estimate</dt>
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
                    {request.customerId !== null && (
                      <button
                        aria-controls={`payment-request-chat-${request.id}`}
                        aria-expanded={openChatRequestId === request.id}
                        className="secondary-button"
                        onClick={() => setOpenChatRequestId(
                          openChatRequestId === request.id ? null : request.id,
                        )}
                        type="button"
                      >
                        {openChatRequestId === request.id ? "Close chat" : "Chat with customer"}
                      </button>
                    )}
                    {request.status === "PENDING" && (
                      <button
                        className="secondary-button"
                        disabled={busyRequestId !== null}
                        onClick={() => void runAction(request, () => cancelPaymentRequest(request.id), "Payment request cancelled.")}
                        type="button"
                      >
                        Cancel request
                      </button>
                    )}
                    {request.status === "ESCROWED" && (
                      <button
                        className="primary-button"
                        disabled={busyRequestId !== null}
                        onClick={() => void runAction(request, () => markPaymentRequestDelivered(request.id), "Request marked delivered. Customer can now simulate release.")}
                        type="button"
                      >
                        Mark delivered
                      </button>
                    )}
                  </div>
                  {openChatRequestId === request.id && request.customerId !== null && (
                    <PaymentRequestChat requestId={request.id} viewerRole="BUSINESS_OWNER" />
                  )}
                </article>
              ))}
            </div>
          )}
        </section>
      </main>
    </DashboardLayout>
  );
}

export default BusinessOwnerPaymentRequestsPage;
