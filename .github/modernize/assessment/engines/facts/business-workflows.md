# Core Business Workflows

DealShield lets business owners request payments from customers. Payment-request acceptance records customer consent; each Transaction stores a separate payment attempt. A local sandbox gateway can simulate payment success for bKash, Nagad, Visa, and Mastercard without connecting to a provider or moving money.

## Domain Entities

| Entity | Service / Bounded Context | Description | Key Relationships |
|---|---|---|---|
| User | Identity and Access | A customer or business owner who participates in the payment-request workflow. | A business owner creates payment requests; a customer receives and responds to them. |
| PaymentRequest | Payment Request Management | A business owner's request for a specified amount and currency, with a customer response. | Belongs to one business owner and one customer; may have one or more Transaction attempts. |
| Transaction | Payment Processing | A durable record of one attempt to execute payment for an accepted PaymentRequest. | Belongs to one PaymentRequest; failed attempts may be retried sequentially, and a successful settlement marks the request paid. |

## Service-to-Domain Mapping

| Service | Domain Context | Owned Entities | External Dependencies |
|---|---|---|---|
| PaymentRequestService | Payment Request Management | PaymentRequest | UserRepository for participant identity; PaymentRequestRepository for persistence. |
| TransactionService | Payment Processing | Transaction | PaymentRequestRepository, TransactionRepository, and the selected PaymentGateway strategy. |

The application currently has a single service boundary and shared persistence. PaymentGateway selects either the local sandbox simulator or a disabled implementation. No real provider communication or callbacks are implemented; the internal outcome-recording operation is reserved for a future verified provider adapter.

## Primary Workflows

### Workflow 1: Request, consent, and payment attempt

1. A business owner submits `POST /api/payment-requests`. The current controller validates the request body; PaymentRequestService verifies the owner's role and that the target user is a customer, then stores a `PENDING` request.
2. The customer reviews their received requests and accepts, declines, or waits. The current service locks the request for update, checks ownership and `PENDING` status, and then changes it to `ACCEPTED`, `DECLINED`, or `CANCELLED`. Acceptance records consent only; it does not mean money has moved.
3. The customer creates a Transaction resource for an accepted request, choosing `BKASH`, `NAGAD`, `VISA`, or `MASTERCARD` and sending a synthetic `sandbox_...` token. The service verifies ownership, serializes attempts, snapshots amount and currency, and stores the attempt as `CREATED`.
4. When `DEALSHIELD_PAYMENT_GATEWAY_MODE=sandbox`, the dummy gateway accepts the synthetic token without checking or receiving card credentials, returns a generated sandbox reference, and immediately completes `CREATED -> PROCESSING -> SUCCEEDED`. The Transaction response includes `simulated: true`; the PaymentRequest is atomically marked `PAID`.
5. When gateway mode is disabled (the default), creation returns HTTP 503 and the database transaction rolls back. The customer and business owner can read successful Transaction resources or list attempts.

Transaction entry points follow resource semantics: `POST /api/payment-requests/{id}/transactions` creates and processes an attempt, `GET /api/transactions/{id}` reads its representation, and `GET /api/payment-requests/{id}/transactions` lists attempts. The create request carries a payment method and synthetic sandbox token, and requires an `Idempotency-Key`; replay returns the existing resource without charging again. Clients cannot directly set a Transaction's status.

## Cross-Service Data Flows

There are no cross-service calls in the current code. The sandbox gateway is a local simulator and never contacts payment networks or mobile-money providers. A future real provider adapter must authenticate callbacks, make processing idempotent, and retain provider references to reconcile unknown outcomes.

## Business Workflow Sequence

<!-- mermaid-checked: every participant uses `participant Id as "Label"`, no \n in aliases/messages/notes, every alt/opt/loop closed by end, no `:` inside any alias -->
```mermaid
sequenceDiagram
    participant Owner as "Business Owner"
    participant Customer as "Customer"
    participant API as "DealShield API"
    participant RequestSvc as "Payment Request Service"
    participant TxSvc as "Transaction Service"
    participant Gateway as "Sandbox Payment Gateway"
    participant DB as "Database"

    Owner->>API: Create payment request
    API->>RequestSvc: Validate owner and customer
    RequestSvc->>DB: Save request as PENDING
    DB-->>RequestSvc: Saved request
    RequestSvc-->>API: Payment request representation
    API-->>Owner: 201 Created

    Customer->>API: Accept payment request
    API->>RequestSvc: Lock request and verify customer ownership
    RequestSvc->>DB: Change PENDING to ACCEPTED
    DB-->>RequestSvc: Updated request
    RequestSvc-->>API: Accepted request
    API-->>Customer: Consent recorded, payment not yet made

    Customer->>API: Create transaction attempt with idempotency key
    API->>TxSvc: Validate accepted request and ownership
    TxSvc->>DB: Save Transaction as CREATED
    alt Sandbox mode enabled
        TxSvc->>Gateway: Simulate charge using method and sandbox token
        Gateway-->>TxSvc: Simulated SUCCEEDED with sandbox reference
        TxSvc->>DB: Set Transaction SUCCEEDED and request PAID
        TxSvc-->>API: Successful Transaction representation
        API-->>Customer: 201 Created with transaction URI
    else Gateway disabled
        TxSvc->>DB: Roll back unprocessed attempt
        TxSvc-->>API: Payment processing unavailable
        API-->>Customer: 503 Service Unavailable
    end
```

## Business Rules & Decision Logic

### Request rules currently implemented

- New requests begin in `PENDING`; only the assigned customer may accept or decline, and only the business owner may cancel.
- Accept, decline, and cancel are allowed only while the request is `PENDING`. The service uses a pessimistic write lock for these changes; invalid transitions return HTTP 409.
- Resource access is restricted to the request's business owner or customer. Nonexistent and non-owned requests are reported as not found.
- Request amounts must be positive with at most two fractional digits, and currency must be a three-letter uppercase code.

The PaymentRequest lifecycle now includes the settlement transition:

| Current state | Allowed next state | Meaning |
|---|---|---|
| `PENDING` | `ACCEPTED`, `DECLINED`, `CANCELLED` | Existing customer and business-owner decisions. |
| `ACCEPTED` | `PAID` | Implemented transition after a Transaction is recorded as successfully settled. |
| `DECLINED`, `CANCELLED`, `PAID` | None | Terminal for payment execution. |

### Transaction lifecycle

| Current state | Allowed next state | Meaning |
|---|---|---|
| `CREATED` | `PROCESSING`, `SUCCEEDED`, `FAILED`, `CANCELLED` | Attempt persisted; a gateway may return a processing or definitive result. |
| `PROCESSING` | `SUCCEEDED`, `FAILED`, `CANCELLED` | Gateway has returned a final result; sandbox success is explicitly simulated. Cancellation is allowed only after provider confirmation. |
| `SUCCEEDED` | None in the initial scope | Terminal settled payment. A future refund workflow should be modeled explicitly, not by rewriting this result. |
| `FAILED` | None | Terminal attempt; a retry creates a new Transaction. |
| `CANCELLED` | None | Terminal attempt; a retry creates a new Transaction if the request remains payable. |

- Only an `ACCEPTED` PaymentRequest can start a Transaction. Declined, cancelled, paid, or otherwise non-accepted requests cannot be charged.
- Transaction amount and currency are copied from the accepted request and are immutable for that attempt. Any amount change requires a new request and fresh customer consent.
- Use a unique idempotency key scoped to the authenticated customer and operation. Replays return the original result and must not submit another charge.
- Permit multiple attempts only sequentially: do not create another while one attempt is `CREATED` or `PROCESSING`; retry only after a provider-confirmed `FAILED` or `CANCELLED` result. Keep unknown outcomes in `PROCESSING` and reconcile them instead of risking another charge.
- When a Transaction reaches `SUCCEEDED`, atomically mark its PaymentRequest `PAID` and prevent further attempts. This uses the `ACCEPTED -> PAID` PaymentRequest transition; settlement is serialized per request.
- The sandbox gateway accepts only synthetic tokens matching `sandbox_test_[A-Za-z0-9_-]{1,96}`. It simulates success and generates a sandbox reference; it does not verify payment credentials or move money.
- Raw card numbers, CVV values, and wallet credentials are not part of the request contract and are never read, persisted, logged, or returned. The synthetic token is transient, redacted from its `toString`, and is not included in the Transaction response.
- Sandbox mode is explicitly enabled with `DEALSHIELD_PAYMENT_GATEWAY_MODE=sandbox`; the default mode is disabled and returns HTTP 503 rather than creating a misleading paid transaction.
- Keep any future real-provider status mapping behind a provider adapter. Treat timeouts as unknown/`PROCESSING`, not `FAILED`; reconcile before allowing a potentially duplicate charge.
- Centralize allowed transitions in a domain transition policy (State pattern/state machine), and apply it to sandbox results and future provider callbacks. Reject invalid transitions with HTTP 409.
- API callers may create attempts and read Transaction representations; only trusted gateway/service code can finalize status. Clients cannot submit a status directly.
- Do not store card or bank credentials in Transaction records. Store provider references and safe diagnostic details only.

The sandbox gateway is not a real bKash, Nagad, Visa, or Mastercard integration and must not be used to represent production settlement. Real-provider contracts, authorization/capture timing, callback authentication, and refund policy remain future decisions. Refund states and endpoints are intentionally excluded until those policies are defined.

### Cross-cutting concerns

- Keep request acceptance and Transaction creation in separate transactional operations: customer consent is not proof of settlement.
- The sandbox gateway is a local call; no provider request or callback is made. For a future real integration, use an outbox or equivalent durable flow so provider calls and local state cannot silently diverge.
- Authenticate customer actions and verify ownership at the service boundary. Authenticate provider callbacks independently; do not rely on the caller's submitted status.
- Record an auditable history of state changes, provider references, timestamps, and safe failure codes. Never expose sensitive provider payloads or credentials in API responses.
