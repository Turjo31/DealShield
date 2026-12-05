package com.ant.dealshield.service;

import com.ant.dealshield.dto.CreateTransactionRequest;
import com.ant.dealshield.dto.TransactionResponse;
import com.ant.dealshield.entity.PaymentRequest;
import com.ant.dealshield.entity.Transaction;
import com.ant.dealshield.entity.User;
import com.ant.dealshield.enums.PaymentRequestStatus;
import com.ant.dealshield.enums.Role;
import com.ant.dealshield.enums.TransactionStatus;
import com.ant.dealshield.exception.InvalidTransactionRequestException;
import com.ant.dealshield.exception.InvalidTransactionStateException;
import com.ant.dealshield.exception.PaymentRequestNotFoundException;
import com.ant.dealshield.exception.TransactionNotFoundException;
import com.ant.dealshield.gateway.PaymentChargeRequest;
import com.ant.dealshield.gateway.PaymentGateway;
import com.ant.dealshield.gateway.PaymentGatewayResult;
import com.ant.dealshield.repository.PaymentRequestRepository;
import com.ant.dealshield.repository.TransactionRepository;
import com.ant.dealshield.repository.UserRepository;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TransactionService {

    private static final int MAX_IDEMPOTENCY_KEY_LENGTH = 128;
    private static final EnumSet<TransactionStatus> ACTIVE_STATUSES =
            EnumSet.of(TransactionStatus.CREATED, TransactionStatus.PROCESSING);

    private final TransactionRepository transactionRepository;
    private final PaymentRequestRepository paymentRequestRepository;
    private final UserRepository userRepository;
    private final PaymentGateway paymentGateway;

    public TransactionService(
            TransactionRepository transactionRepository,
            PaymentRequestRepository paymentRequestRepository,
            UserRepository userRepository,
            PaymentGateway paymentGateway) {
        this.transactionRepository = transactionRepository;
        this.paymentRequestRepository = paymentRequestRepository;
        this.userRepository = userRepository;
        this.paymentGateway = paymentGateway;
    }

    @Transactional
    public TransactionCreationResult create(
            String authenticatedSubject,
            Long paymentRequestId,
            String idempotencyKey,
            CreateTransactionRequest paymentDetails) {
        User customer = findActor(authenticatedSubject, Role.CUSTOMER);
        validateIdempotencyKey(idempotencyKey);
        validatePaymentDetails(paymentDetails);
        PaymentRequest paymentRequest = paymentRequestRepository
                .findByIdForUpdate(paymentRequestId)
                .filter(request -> request.getCustomer() != null
                        && request.getCustomer().getId().equals(customer.getId()))
                .orElseThrow(PaymentRequestNotFoundException::new);

        Optional<Transaction> existingTransaction =
                transactionRepository.findByPaymentRequestIdAndIdempotencyKey(
                        paymentRequestId, idempotencyKey);
        if (existingTransaction.isPresent()) {
            if (existingTransaction.get().getPaymentMethod() != paymentDetails.paymentMethod()) {
                throw new InvalidTransactionRequestException(
                        "Idempotency-Key was already used with a different payment method");
            }
            return new TransactionCreationResult(toResponse(existingTransaction.get()), false);
        }
        if (paymentRequest.getStatus() != PaymentRequestStatus.ACCEPTED) {
            throw new InvalidTransactionStateException(
                    "Only accepted payment requests can start a transaction");
        }
        if (transactionRepository.existsByPaymentRequestIdAndStatusIn(
                paymentRequestId, ACTIVE_STATUSES)) {
            throw new InvalidTransactionStateException(
                    "A transaction attempt is already in progress");
        }

        Transaction transaction =
                new Transaction(paymentRequest, paymentDetails.paymentMethod(), idempotencyKey);
        transaction = transactionRepository.save(transaction);
        transaction.transitionTo(TransactionStatus.PROCESSING);

        PaymentGatewayResult gatewayResult = paymentGateway.charge(new PaymentChargeRequest(
                paymentDetails.paymentMethod(),
                paymentDetails.sandboxToken(),
                transaction.getCustomerChargeAmount(),
                transaction.getCurrency(),
                idempotencyKey));
        if (gatewayResult == null
                || gatewayResult.status() == null
                || gatewayResult.status() == TransactionStatus.CREATED) {
            throw new InvalidTransactionStateException(
                    "Payment gateway returned an invalid transaction outcome");
        }
        if (gatewayResult.status() != TransactionStatus.PROCESSING) {
            transaction.transitionTo(gatewayResult.status());
        }
        transaction.setProviderReference(gatewayResult.providerReference());
        transaction.setSimulated(gatewayResult.simulated());
        if (gatewayResult.status() == TransactionStatus.SUCCEEDED) {
            paymentRequest.setStatus(PaymentRequestStatus.ESCROWED);
        }
        return new TransactionCreationResult(
                toResponse(transactionRepository.save(transaction)), true);
    }

    @Transactional(readOnly = true)
    public TransactionResponse getById(String authenticatedSubject, Long transactionId) {
        User actor = findActor(authenticatedSubject, null);
        Transaction transaction = transactionRepository.findById(transactionId)
                .filter(value -> belongsTo(value.getPaymentRequest(), actor))
                .orElseThrow(TransactionNotFoundException::new);
        return toResponse(transaction);
    }

    @Transactional(readOnly = true)
    public List<TransactionResponse> getForPaymentRequest(
            String authenticatedSubject, Long paymentRequestId) {
        User actor = findActor(authenticatedSubject, null);
        PaymentRequest paymentRequest = paymentRequestRepository.findById(paymentRequestId)
                .filter(request -> belongsTo(request, actor))
                .orElseThrow(PaymentRequestNotFoundException::new);
        return transactionRepository
                .findAllByPaymentRequestIdOrderByCreatedAtDesc(paymentRequest.getId()).stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<TransactionResponse> getForCustomer(String authenticatedSubject) {
        User customer = findActor(authenticatedSubject, Role.CUSTOMER);
        return transactionRepository
                .findAllByPaymentRequest_Customer_IdOrderByCreatedAtDesc(customer.getId())
                .stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional
    public TransactionResponse releaseEscrow(String authenticatedSubject, Long paymentRequestId) {
        User customer = findActor(authenticatedSubject, Role.CUSTOMER);
        PaymentRequest paymentRequest = paymentRequestRepository.findByIdForUpdate(paymentRequestId)
                .filter(request -> request.getCustomer() != null
                        && request.getCustomer().getId().equals(customer.getId()))
                .orElseThrow(PaymentRequestNotFoundException::new);

        if (paymentRequest.getStatus() == PaymentRequestStatus.RELEASED) {
            return transactionRepository
                    .findFirstByPaymentRequestIdAndStatusOrderByCreatedAtDesc(
                            paymentRequestId, TransactionStatus.RELEASED)
                    .map(this::toResponse)
                    .orElseThrow(() -> new InvalidTransactionStateException(
                            "Released payment has no completed transaction"));
        }
        if (paymentRequest.getStatus() != PaymentRequestStatus.DELIVERED) {
            throw new InvalidTransactionStateException(
                    "Only delivered requests can release escrow");
        }

        Transaction transaction = transactionRepository
                .findFirstByPaymentRequestIdAndStatusOrderByCreatedAtDesc(
                        paymentRequestId, TransactionStatus.SUCCEEDED)
                .orElseThrow(() -> new InvalidTransactionStateException(
                        "No successful sandbox payment is available for release"));
        transaction.transitionTo(TransactionStatus.RELEASED);
        paymentRequest.setStatus(PaymentRequestStatus.RELEASED);
        paymentRequestRepository.save(paymentRequest);
        return toResponse(transactionRepository.save(transaction));
    }

    @Transactional
    public TransactionResponse recordProviderOutcome(
            Long transactionId, TransactionStatus outcome) {
        if (outcome == null
                || outcome == TransactionStatus.CREATED) {
            throw new InvalidTransactionStateException(
                    "A provider outcome must be a processing or terminal transaction status");
        }

        Transaction transaction = transactionRepository.findByIdForUpdate(transactionId)
                .orElseThrow(TransactionNotFoundException::new);
        if (transaction.getStatus() == outcome
                || (transaction.getStatus() == TransactionStatus.RELEASED
                        && outcome == TransactionStatus.SUCCEEDED)) {
            return toResponse(transaction);
        }

        PaymentRequest paymentRequest = null;
        if (outcome == TransactionStatus.SUCCEEDED) {
            paymentRequest = paymentRequestRepository
                    .findByIdForUpdate(transaction.getPaymentRequest().getId())
                    .orElseThrow(PaymentRequestNotFoundException::new);
            if (paymentRequest.getStatus() != PaymentRequestStatus.ACCEPTED) {
                throw new InvalidTransactionStateException(
                        "Only an accepted payment request can be marked as escrowed");
            }
        }

        transaction.transitionTo(outcome);
        if (paymentRequest != null) {
            paymentRequest.setStatus(PaymentRequestStatus.ESCROWED);
        }
        return toResponse(transactionRepository.save(transaction));
    }

    private boolean belongsTo(PaymentRequest paymentRequest, User actor) {
        return paymentRequest.getBusinessOwner().getId().equals(actor.getId())
                || (paymentRequest.getCustomer() != null
                        && paymentRequest.getCustomer().getId().equals(actor.getId()));
    }

    private User findActor(String authenticatedSubject, Role requiredRole) {
        if (authenticatedSubject == null || authenticatedSubject.isBlank()) {
            throw new AccessDeniedException("Transaction access denied");
        }

        final long userId;
        try {
            userId = Long.parseLong(authenticatedSubject);
        } catch (NumberFormatException exception) {
            throw new AccessDeniedException("Transaction access denied");
        }

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new AccessDeniedException("Transaction access denied"));
        if (requiredRole != null && user.getRole() != requiredRole) {
            throw new AccessDeniedException("Transaction access denied");
        }
        if (requiredRole == null
                && user.getRole() != Role.CUSTOMER
                && user.getRole() != Role.BUSINESS_OWNER) {
            throw new AccessDeniedException("Transaction access denied");
        }
        return user;
    }

    private void validateIdempotencyKey(String idempotencyKey) {
        if (idempotencyKey == null
                || idempotencyKey.isBlank()
                || idempotencyKey.length() > MAX_IDEMPOTENCY_KEY_LENGTH) {
            throw new InvalidTransactionRequestException(
                    "Idempotency-Key must contain between 1 and "
                            + MAX_IDEMPOTENCY_KEY_LENGTH
                            + " characters");
        }
    }

    private void validatePaymentDetails(CreateTransactionRequest paymentDetails) {
        if (paymentDetails == null
                || paymentDetails.paymentMethod() == null
                || paymentDetails.sandboxToken() == null
                || !paymentDetails.sandboxToken().matches("sandbox_test_[A-Za-z0-9_-]{1,96}")) {
            throw new InvalidTransactionRequestException(
                    "A supported payment method and synthetic sandbox token are required");
        }
    }

    private TransactionResponse toResponse(Transaction transaction) {
        return new TransactionResponse(
                transaction.getId(),
                transaction.getPaymentRequest().getId(),
                transaction.getAmount(),
                transaction.getCommissionAmount(),
                transaction.getCustomerChargeAmount(),
                transaction.getCommissionMode(),
                transaction.getCurrency(),
                transaction.getPaymentMethod(),
                transaction.getProviderReference(),
                Boolean.TRUE.equals(transaction.getSimulated()),
                transaction.getStatus(),
                transaction.getCreatedAt(),
                transaction.getUpdatedAt());
    }
}
