# Core Business Workflows

DealShield lets business owners request payments from customers. The existing payment-request flow records customer consent; the proposed Transaction lifecycle separately tracks payment execution and settlement.

## Domain Entities

| Entity | Service / Bounded Context | Description | Key Relationships |
|---|---|---|---|
| User | Identity and Access | A customer or business owner who participates in the payment-request workflow. | A business owner creates payment requests; a customer receives and responds to them. |
| PaymentRequest | Payment Request Management | A business owner's request for a specified amount and currency, with a customer response. | Belongs to one business owner and one customer; may have one or more proposed Transaction attempts. |
| Transaction (proposed) | Payment Processing | A durable record of one attempt to execute payment for an accepted PaymentRequest. | Belongs to one PaymentRequest; multiple failed attempts may exist, but at most one attempt may settle successfully. |

## Service-to-Domain Mapping

| Service | Domain Context | Owned Entities | External Dependencies |
|---|---|---|---|
| PaymentRequestService | Payment Request Management | PaymentRequest | UserRepository for participant identity; PaymentRequestRepository for persistence. |
| TransactionService (proposed) | Payment Processing | Transaction | PaymentRequest access, TransactionRepository, and a payment-provider adapter. No Transaction service or payment-provider integration currently exists. |

The application currently has a single service boundary and shared persistence. The payment provider is a future external dependency; provider communication and callbacks must not be treated as implemented behavior.

## Primary Workflows

### Workflow 1: Request, consent, and payment attempt

1. A business owner submits `POST /api/payment-requests`. The current controller validates the request body; PaymentRequestService verifies the owner's role and that the target user is a customer, then stores a `PENDING` request.
2. The customer reviews their received requests and accepts, declines, or waits. The current service locks the request for update, checks ownership and `PENDING` status, and then changes it to `ACCEPTED`, `DECLINED`, or `CANCELLED`. Acceptance records consent only; it does not mean money has moved.
3. **Proposed:** The customer starts a payment attempt for an accepted request by creating a Transaction resource. The service validates ownership, status, amount, and currency against the accepted PaymentRequest, persists the attempt, and submits it to a payment provider.
4. **Proposed:** The attempt becomes `SUCCEEDED`, `FAILED`, or stays `PROCESSING` based on a verified provider result. The customer can read the Transaction resource to see its current outcome.
5. **Proposed:** After a confirmed failed or cancelled attempt, the customer may create a new attempt. A duplicate create request with the same idempotency key returns the existing attempt rather than charging again. An unknown provider outcome remains `PROCESSING` until reconciled; it is not retryable.

Proposed transaction entry points follow resource semantics: `POST /api/payment-requests/{id}/transactions` creates an attempt, `GET /api/transactions/{id}` reads its representation, and `GET /api/payment-requests/{id}/transactions` lists attempts. Clients cannot directly set a Transaction's status. Cancellation should be represented as a cancellation request resource/action and must not claim success until the provider confirms it.

## Cross-Service Data Flows

There are no cross-service calls in the current code. The proposed flow is TransactionService to a payment-provider adapter. Provider callbacks or reconciliation results update the persisted Transaction through the same transition rules as synchronous responses. The application must verify provider authenticity, make callback processing idempotent, and retain enough provider references to reconcile unknown outcomes.

## Business Workflow Sequence

<!-- mermaid-checked: every participant uses `participant Id as "Label"`, no \n in aliases/messages/notes, every alt/opt/loop closed by end, no `:` inside any alias -->
```mermaid
sequenceDiagram
    participant Owner as "Business Owner"
    participant Customer as "Customer"
    participant API as "DealShield API"
    participant RequestSvc as "Payment Request Service"
    participant TxSvc as "Transaction Service (proposed)"
    participant Provider as "Payment Provider (future)"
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
    TxSvc->>Provider: Submit payment attempt
    alt Provider confirms payment
        Provider-->>TxSvc: Payment succeeded
        TxSvc->>DB: Record SUCCEEDED once
        TxSvc-->>API: Transaction representation
        API-->>Customer: 201 Created with transaction URI
    else Provider declines payment
        Provider-->>TxSvc: Payment failed
        TxSvc->>DB: Record FAILED and safe failure details
        TxSvc-->>API: Failed transaction representation
        API-->>Customer: 201 Created with transaction URI
    else Provider outcome is pending or unknown
        Provider-->>TxSvc: No final result yet
        TxSvc->>DB: Record PROCESSING
        TxSvc-->>API: Processing transaction representation
        API-->>Customer: 202 Accepted with transaction URI
        Provider-)API: Send authenticated result callback
        API->>TxSvc: Verify and apply result idempotently
        TxSvc->>DB: Record final state if transition is valid
    end
```

## Business Rules & Decision Logic

### Request rules currently implemented

- New requests begin in `PENDING`; only the assigned customer may accept or decline, and only the business owner may cancel.
- Accept, decline, and cancel are allowed only while the request is `PENDING`. The service uses a pessimistic write lock for these changes; invalid transitions return HTTP 409.
- Resource access is restricted to the request's business owner or customer. Nonexistent and non-owned requests are reported as not found.
- Request amounts must be positive with at most two fractional digits, and currency must be a three-letter uppercase code.

For the proposed settlement integration, extend the PaymentRequest lifecycle as follows:

| Current state | Allowed next state | Meaning |
|---|---|---|
| `PENDING` | `ACCEPTED`, `DECLINED`, `CANCELLED` | Existing customer and business-owner decisions. |
| `ACCEPTED` | `PAID` | Proposed transition after a Transaction is confirmed as successfully settled. |
| `DECLINED`, `CANCELLED`, `PAID` | None | Terminal for payment execution. |

### Proposed Transaction lifecycle

| Current state | Allowed next state | Meaning |
|---|---|---|
| `CREATED` | `PROCESSING`, `SUCCEEDED`, `FAILED`, `CANCELLED` | Attempt persisted; provider submission may be pending or may return a definitive result immediately. |
| `PROCESSING` | `SUCCEEDED`, `FAILED`, `CANCELLED` | Provider has returned a verified final result. Cancellation is allowed only after provider confirmation. |
| `SUCCEEDED` | None in the initial scope | Terminal settled payment. A future refund workflow should be modeled explicitly, not by rewriting this result. |
| `FAILED` | None | Terminal attempt; a retry creates a new Transaction. |
| `CANCELLED` | None | Terminal attempt; a retry creates a new Transaction if the request remains payable. |

- Only an `ACCEPTED` PaymentRequest can start a Transaction. Declined, cancelled, paid, or otherwise non-accepted requests cannot be charged.
- Transaction amount and currency are copied from the accepted request and are immutable for that attempt. Any amount change requires a new request and fresh customer consent.
- Use a unique idempotency key scoped to the authenticated customer and operation. Replays return the original result and must not submit another charge.
- Permit multiple attempts only sequentially: do not create another while one attempt is `CREATED` or `PROCESSING`; retry only after a provider-confirmed `FAILED` or `CANCELLED` result. Keep unknown outcomes in `PROCESSING` and reconcile them instead of risking another charge.
- When a Transaction reaches `SUCCEEDED`, atomically mark its PaymentRequest `PAID` and prevent further attempts. This adds a proposed `ACCEPTED -> PAID` PaymentRequest transition; serialize settlement per request and enforce uniqueness in persistence where supported.
- Keep provider status mapping behind a provider adapter. Treat timeouts as unknown/`PROCESSING`, not `FAILED`; reconcile before allowing a potentially duplicate charge.
- Centralize allowed transitions in a domain transition policy (State pattern/state machine), and apply it to API actions and provider callbacks. Reject invalid transitions with HTTP 409.
- API callers may create attempts, request cancellation, and read Transaction representations; only verified provider results or reconciliation may finalize settlement status.
- Do not store card or bank credentials in Transaction records. Store provider references and safe diagnostic details only.

The exact payment-provider contract, authorization/capture timing, and refund policy remain product decisions. Refund states and endpoints are intentionally excluded until those policies are defined.

### Cross-cutting concerns

- Keep request acceptance and Transaction creation in separate transactional operations: customer consent is not proof of settlement.
- Persist a Transaction before contacting the provider. Use idempotent provider requests and durable reconciliation for failures between provider submission and local persistence.
- Authenticate customer actions and verify ownership at the service boundary. Authenticate provider callbacks independently; do not rely on the caller's submitted status.
- Record an auditable history of state changes, provider references, timestamps, and safe failure codes. Never expose sensitive provider payloads or credentials in API responses.
