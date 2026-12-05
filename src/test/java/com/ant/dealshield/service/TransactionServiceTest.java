package com.ant.dealshield.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ant.dealshield.dto.CreateTransactionRequest;
import com.ant.dealshield.dto.TransactionResponse;
import com.ant.dealshield.entity.PaymentRequest;
import com.ant.dealshield.entity.Transaction;
import com.ant.dealshield.entity.User;
import com.ant.dealshield.enums.CommissionMode;
import com.ant.dealshield.enums.PaymentMethod;
import com.ant.dealshield.enums.PaymentRequestStatus;
import com.ant.dealshield.enums.Role;
import com.ant.dealshield.enums.TransactionStatus;
import com.ant.dealshield.exception.InvalidTransactionStateException;
import com.ant.dealshield.exception.PaymentRequestNotFoundException;
import com.ant.dealshield.gateway.PaymentChargeRequest;
import com.ant.dealshield.gateway.PaymentGateway;
import com.ant.dealshield.gateway.PaymentGatewayResult;
import com.ant.dealshield.repository.PaymentRequestRepository;
import com.ant.dealshield.repository.TransactionRepository;
import com.ant.dealshield.repository.UserRepository;
import java.math.BigDecimal;
import org.mockito.ArgumentCaptor;
import java.util.EnumSet;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

class TransactionServiceTest {

    private final TransactionRepository transactionRepository = mock(TransactionRepository.class);
    private final PaymentRequestRepository paymentRequestRepository =
            mock(PaymentRequestRepository.class);
    private final UserRepository userRepository = mock(UserRepository.class);
    private final PaymentGateway paymentGateway = mock(PaymentGateway.class);
    private final TransactionService service = new TransactionService(
            transactionRepository, paymentRequestRepository, userRepository, paymentGateway);

    @Test
    void customerCreatesTransactionForAcceptedRequest() {
        User customer = user(20L, Role.CUSTOMER);
        PaymentRequest request = paymentRequest(PaymentRequestStatus.ACCEPTED);
        when(userRepository.findById(20L)).thenReturn(Optional.of(customer));
        when(paymentRequestRepository.findByIdForUpdate(50L)).thenReturn(Optional.of(request));
        when(transactionRepository.findByPaymentRequestIdAndIdempotencyKey(50L, "retry-1"))
                .thenReturn(Optional.empty());
        when(transactionRepository.existsByPaymentRequestIdAndStatusIn(
                        50L, EnumSet.of(TransactionStatus.CREATED, TransactionStatus.PROCESSING)))
                .thenReturn(false);
        when(paymentGateway.charge(any()))
                .thenReturn(new PaymentGatewayResult(
                        TransactionStatus.SUCCEEDED, "sandbox-ref-100", true));
        when(transactionRepository.save(any(Transaction.class))).thenAnswer(invocation -> {
            Transaction transaction = invocation.getArgument(0);
            ReflectionTestUtils.setField(transaction, "id", 100L);
            return transaction;
        });

        TransactionCreationResult result = service.create(
                "20", 50L, "retry-1",
                new CreateTransactionRequest(PaymentMethod.VISA, "sandbox_test_123"));

        assertTrue(result.created());
        assertEquals(100L, result.transaction().id());
        assertEquals(50L, result.transaction().paymentRequestId());
        assertEquals(new BigDecimal("25.50"), result.transaction().amount());
        assertEquals(new BigDecimal("1.02"), result.transaction().commissionAmount());
        assertEquals(new BigDecimal("25.50"), result.transaction().customerChargeAmount());
        assertEquals(CommissionMode.DEDUCT_FROM_PAYOUT, result.transaction().commissionMode());
        assertEquals("USD", result.transaction().currency());
        assertEquals(PaymentMethod.VISA, result.transaction().paymentMethod());
        assertEquals("sandbox-ref-100", result.transaction().providerReference());
        assertTrue(result.transaction().simulated());
        assertEquals(TransactionStatus.SUCCEEDED, result.transaction().status());
        assertEquals(PaymentRequestStatus.ESCROWED, request.getStatus());
        ArgumentCaptor<PaymentChargeRequest> chargeRequest =
                ArgumentCaptor.forClass(PaymentChargeRequest.class);
        verify(paymentGateway).charge(chargeRequest.capture());
        assertEquals(new BigDecimal("25.50"), chargeRequest.getValue().amount());
    }

    @Test
    void addingCommissionToCustomerChargeIncreasesGatewayAmount() {
        User customer = user(20L, Role.CUSTOMER);
        PaymentRequest request = paymentRequest(PaymentRequestStatus.ACCEPTED);
        request.setCommissionMode(CommissionMode.ADD_TO_CUSTOMER);
        when(userRepository.findById(20L)).thenReturn(Optional.of(customer));
        when(paymentRequestRepository.findByIdForUpdate(50L)).thenReturn(Optional.of(request));
        when(transactionRepository.findByPaymentRequestIdAndIdempotencyKey(50L, "retry-1"))
                .thenReturn(Optional.empty());
        when(transactionRepository.existsByPaymentRequestIdAndStatusIn(
                        50L, EnumSet.of(TransactionStatus.CREATED, TransactionStatus.PROCESSING)))
                .thenReturn(false);
        when(paymentGateway.charge(any()))
                .thenReturn(new PaymentGatewayResult(
                        TransactionStatus.SUCCEEDED, "sandbox-ref-100", true));
        when(transactionRepository.save(any(Transaction.class))).thenAnswer(invocation -> {
            Transaction transaction = invocation.getArgument(0);
            ReflectionTestUtils.setField(transaction, "id", 100L);
            return transaction;
        });

        TransactionCreationResult result = service.create(
                "20", 50L, "retry-1",
                new CreateTransactionRequest(PaymentMethod.VISA, "sandbox_test_123"));

        assertEquals(new BigDecimal("1.02"), result.transaction().commissionAmount());
        assertEquals(new BigDecimal("26.52"), result.transaction().customerChargeAmount());
        assertEquals(new BigDecimal("25.50"), result.transaction().amount());
        ArgumentCaptor<PaymentChargeRequest> chargeRequest =
                ArgumentCaptor.forClass(PaymentChargeRequest.class);
        verify(paymentGateway).charge(chargeRequest.capture());
        assertEquals(new BigDecimal("26.52"), chargeRequest.getValue().amount());
    }

    @Test
    void commissionRoundsHalfUpToCurrencyPrecision() {
        PaymentRequest request = paymentRequest(PaymentRequestStatus.ACCEPTED);
        request.setAmount(new BigDecimal("0.13"));

        Transaction transaction =
                new Transaction(request, PaymentMethod.VISA, "retry-rounding");

        assertEquals(new BigDecimal("0.01"), transaction.getCommissionAmount());
        assertEquals(new BigDecimal("0.12"), transaction.getOwnerPayoutAmount());
    }

    @Test
    void retryWithSameIdempotencyKeyReturnsExistingTransaction() {
        User customer = user(20L, Role.CUSTOMER);
        PaymentRequest request = paymentRequest(PaymentRequestStatus.ESCROWED);
        Transaction existing = transaction(request, "retry-1", TransactionStatus.SUCCEEDED);
        ReflectionTestUtils.setField(existing, "id", 100L);
        when(userRepository.findById(20L)).thenReturn(Optional.of(customer));
        when(paymentRequestRepository.findByIdForUpdate(50L)).thenReturn(Optional.of(request));
        when(transactionRepository.findByPaymentRequestIdAndIdempotencyKey(50L, "retry-1"))
                .thenReturn(Optional.of(existing));

        TransactionCreationResult result = service.create(
                "20", 50L, "retry-1",
                new CreateTransactionRequest(PaymentMethod.VISA, "sandbox_test_123"));

        assertFalse(result.created());
        assertEquals(100L, result.transaction().id());
        assertEquals(TransactionStatus.SUCCEEDED, result.transaction().status());
        verify(transactionRepository, never()).save(any(Transaction.class));
        verify(paymentGateway, never()).charge(any());
    }

    @Test
    void cannotCreateTransactionForUnacceptedRequest() {
        when(userRepository.findById(20L)).thenReturn(Optional.of(user(20L, Role.CUSTOMER)));
        when(paymentRequestRepository.findByIdForUpdate(50L))
                .thenReturn(Optional.of(paymentRequest(PaymentRequestStatus.PENDING)));
        when(transactionRepository.findByPaymentRequestIdAndIdempotencyKey(50L, "retry-1"))
                .thenReturn(Optional.empty());

        assertThrows(
                InvalidTransactionStateException.class,
                () -> service.create(
                        "20", 50L, "retry-1",
                        new CreateTransactionRequest(PaymentMethod.VISA, "sandbox_test_123")));
    }

    @Test
    void cannotCreateAnotherAttemptWhileOneIsActive() {
        when(userRepository.findById(20L)).thenReturn(Optional.of(user(20L, Role.CUSTOMER)));
        when(paymentRequestRepository.findByIdForUpdate(50L))
                .thenReturn(Optional.of(paymentRequest(PaymentRequestStatus.ACCEPTED)));
        when(transactionRepository.findByPaymentRequestIdAndIdempotencyKey(50L, "retry-2"))
                .thenReturn(Optional.empty());
        when(transactionRepository.existsByPaymentRequestIdAndStatusIn(
                        50L, EnumSet.of(TransactionStatus.CREATED, TransactionStatus.PROCESSING)))
                .thenReturn(true);

        assertThrows(
                InvalidTransactionStateException.class,
                () -> service.create(
                        "20", 50L, "retry-2",
                        new CreateTransactionRequest(PaymentMethod.VISA, "sandbox_test_123")));
    }

    @Test
    void successfulProviderResultMarksRequestPaidAndCanBeReplayed() {
        PaymentRequest request = paymentRequest(PaymentRequestStatus.ACCEPTED);
        Transaction transaction = transaction(request, "retry-1", TransactionStatus.PROCESSING);
        ReflectionTestUtils.setField(transaction, "id", 100L);
        when(transactionRepository.findByIdForUpdate(100L)).thenReturn(Optional.of(transaction));
        when(paymentRequestRepository.findByIdForUpdate(50L)).thenReturn(Optional.of(request));
        when(transactionRepository.save(transaction)).thenReturn(transaction);

        TransactionResponse response =
                service.recordProviderOutcome(100L, TransactionStatus.SUCCEEDED);
        service.recordProviderOutcome(100L, TransactionStatus.SUCCEEDED);

        assertEquals(TransactionStatus.SUCCEEDED, response.status());
        assertEquals(PaymentRequestStatus.ESCROWED, request.getStatus());
        verify(paymentRequestRepository).findByIdForUpdate(50L);
    }

    @Test
    void customerReleasesEscrowOnlyAfterBusinessOwnerMarksDelivery() {
        User customer = user(20L, Role.CUSTOMER);
        PaymentRequest request = paymentRequest(PaymentRequestStatus.DELIVERED);
        Transaction transaction = transaction(request, "retry-1", TransactionStatus.SUCCEEDED);
        ReflectionTestUtils.setField(transaction, "id", 100L);
        when(userRepository.findById(20L)).thenReturn(Optional.of(customer));
        when(paymentRequestRepository.findByIdForUpdate(50L)).thenReturn(Optional.of(request));
        when(transactionRepository
                        .findFirstByPaymentRequestIdAndStatusOrderByCreatedAtDesc(
                                50L, TransactionStatus.SUCCEEDED))
                .thenReturn(Optional.of(transaction));
        when(transactionRepository.save(transaction)).thenReturn(transaction);

        TransactionResponse response = service.releaseEscrow("20", 50L);

        assertEquals(TransactionStatus.RELEASED, response.status());
        assertEquals(PaymentRequestStatus.RELEASED, request.getStatus());
        verify(paymentRequestRepository).save(request);
    }

    @Test
    void customerCannotReleaseEscrowBeforeDelivery() {
        when(userRepository.findById(20L)).thenReturn(Optional.of(user(20L, Role.CUSTOMER)));
        when(paymentRequestRepository.findByIdForUpdate(50L))
                .thenReturn(Optional.of(paymentRequest(PaymentRequestStatus.ESCROWED)));

        assertThrows(
                InvalidTransactionStateException.class,
                () -> service.releaseEscrow("20", 50L));
        verify(transactionRepository, never())
                .findFirstByPaymentRequestIdAndStatusOrderByCreatedAtDesc(
                        50L, TransactionStatus.SUCCEEDED);
    }

    @Test
    void customerCannotCreateTransactionForAnotherCustomersRequest() {
        when(userRepository.findById(21L)).thenReturn(Optional.of(user(21L, Role.CUSTOMER)));
        when(paymentRequestRepository.findByIdForUpdate(50L))
                .thenReturn(Optional.of(paymentRequest(PaymentRequestStatus.ACCEPTED)));

        assertThrows(
                PaymentRequestNotFoundException.class,
                () -> service.create(
                        "21", 50L, "retry-1",
                        new CreateTransactionRequest(PaymentMethod.VISA, "sandbox_test_123")));
    }

    private User user(Long id, Role role) {
        User user = new User();
        user.setId(id);
        user.setRole(role);
        return user;
    }

    private PaymentRequest paymentRequest(PaymentRequestStatus status) {
        PaymentRequest request = new PaymentRequest();
        request.setId(50L);
        request.setBusinessOwner(user(10L, Role.BUSINESS_OWNER));
        request.setCustomer(user(20L, Role.CUSTOMER));
        request.setAmount(new BigDecimal("25.50"));
        request.setCurrency("USD");
        request.setCommissionMode(CommissionMode.DEDUCT_FROM_PAYOUT);
        request.setStatus(status);
        return request;
    }

    private Transaction transaction(
            PaymentRequest request, String idempotencyKey, TransactionStatus status) {
        Transaction transaction = new Transaction(request, PaymentMethod.VISA, idempotencyKey);
        if (status == TransactionStatus.PROCESSING) {
            transaction.transitionTo(TransactionStatus.PROCESSING);
        } else if (status != TransactionStatus.CREATED) {
            transaction.transitionTo(TransactionStatus.PROCESSING);
            transaction.transitionTo(status);
        }
        return transaction;
    }
}
