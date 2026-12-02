package com.ant.dealshield.service;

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

    public TransactionService(
            TransactionRepository transactionRepository,
            PaymentRequestRepository paymentRequestRepository,
            UserRepository userRepository) {
        this.transactionRepository = transactionRepository;
        this.paymentRequestRepository = paymentRequestRepository;
        this.userRepository = userRepository;
    }

    @Transactional
    public TransactionCreationResult create(
            String authenticatedSubject, Long paymentRequestId, String idempotencyKey) {
        User customer = findActor(authenticatedSubject, Role.CUSTOMER);
        validateIdempotencyKey(idempotencyKey);
        PaymentRequest paymentRequest = paymentRequestRepository
                .findByIdForUpdate(paymentRequestId)
                .filter(request -> request.getCustomer().getId().equals(customer.getId()))
                .orElseThrow(PaymentRequestNotFoundException::new);

        Optional<Transaction> existingTransaction =
                transactionRepository.findByPaymentRequestIdAndIdempotencyKey(
                        paymentRequestId, idempotencyKey);
        if (existingTransaction.isPresent()) {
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

        Transaction transaction = new Transaction(paymentRequest, idempotencyKey);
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
        if (transaction.getStatus() == outcome) {
            return toResponse(transaction);
        }

        PaymentRequest paymentRequest = null;
        if (outcome == TransactionStatus.SUCCEEDED) {
            paymentRequest = paymentRequestRepository
                    .findByIdForUpdate(transaction.getPaymentRequest().getId())
                    .orElseThrow(PaymentRequestNotFoundException::new);
            if (paymentRequest.getStatus() != PaymentRequestStatus.ACCEPTED) {
                throw new InvalidTransactionStateException(
                        "Only an accepted payment request can be marked as paid");
            }
        }

        transaction.transitionTo(outcome);
        if (paymentRequest != null) {
            paymentRequest.setStatus(PaymentRequestStatus.PAID);
        }
        return toResponse(transactionRepository.save(transaction));
    }

    private boolean belongsTo(PaymentRequest paymentRequest, User actor) {
        return paymentRequest.getBusinessOwner().getId().equals(actor.getId())
                || paymentRequest.getCustomer().getId().equals(actor.getId());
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

    private TransactionResponse toResponse(Transaction transaction) {
        return new TransactionResponse(
                transaction.getId(),
                transaction.getPaymentRequest().getId(),
                transaction.getAmount(),
                transaction.getCurrency(),
                transaction.getStatus(),
                transaction.getCreatedAt(),
                transaction.getUpdatedAt());
    }
}
