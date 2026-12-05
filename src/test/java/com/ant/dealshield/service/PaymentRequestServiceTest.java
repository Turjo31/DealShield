package com.ant.dealshield.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ant.dealshield.dto.CreatePaymentRequest;
import com.ant.dealshield.dto.PaymentRequestResponse;
import com.ant.dealshield.entity.PaymentRequest;
import com.ant.dealshield.entity.User;
import com.ant.dealshield.enums.CommissionMode;
import com.ant.dealshield.enums.PaymentRequestStatus;
import com.ant.dealshield.enums.Role;
import com.ant.dealshield.exception.InvalidPaymentRequestStateException;
import com.ant.dealshield.exception.PaymentRequestNotFoundException;
import com.ant.dealshield.repository.PaymentRequestRepository;
import com.ant.dealshield.repository.UserRepository;
import java.math.BigDecimal;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;

class PaymentRequestServiceTest {

    private final PaymentRequestRepository paymentRequestRepository =
            mock(PaymentRequestRepository.class);
    private final UserRepository userRepository = mock(UserRepository.class);
    private final NotificationService notificationService = mock(NotificationService.class);
    private final PaymentRequestService service =
            new PaymentRequestService(
                    paymentRequestRepository, userRepository, notificationService);

    @Test
    void businessOwnerCreatesPendingRequestForCustomer() {
        User businessOwner = user(10L, Role.BUSINESS_OWNER);
        User customer = user(20L, Role.CUSTOMER);
        when(userRepository.findById(10L)).thenReturn(Optional.of(businessOwner));
        when(userRepository.findByEmailIgnoreCase("user20@example.com"))
                .thenReturn(Optional.of(customer));
        when(paymentRequestRepository.save(org.mockito.ArgumentMatchers.any(PaymentRequest.class)))
                .thenAnswer(invocation -> {
                    PaymentRequest request = invocation.getArgument(0);
                    request.setId(100L);
                    return request;
                });

        PaymentRequestResponse response = service.create(
                "10",
                new CreatePaymentRequest(
                        "USER20@EXAMPLE.COM", "  Invoice  ", "Monthly service",
                        new BigDecimal("25.50"), "USD", CommissionMode.ADD_TO_CUSTOMER));

        assertEquals(100L, response.id());
        assertEquals(10L, response.businessOwnerId());
        assertEquals(20L, response.customerId());
        assertEquals("user20@example.com", response.customerEmail());
        assertEquals("Invoice", response.title());
        assertEquals(PaymentRequestStatus.PENDING, response.status());
        assertEquals(new BigDecimal("25.50"), response.amount());
        assertEquals(CommissionMode.ADD_TO_CUSTOMER, response.commissionMode());
        verify(paymentRequestRepository)
                .save(org.mockito.ArgumentMatchers.any(PaymentRequest.class));
        verify(notificationService)
                .notifyCustomerOfNewPaymentRequest(
                        org.mockito.ArgumentMatchers.eq(customer),
                        org.mockito.ArgumentMatchers.any(PaymentRequest.class));
    }

    @Test
    void businessOwnerCanCreateRequestForUnregisteredEmail() {
        User businessOwner = user(10L, Role.BUSINESS_OWNER);
        when(userRepository.findById(10L)).thenReturn(Optional.of(businessOwner));
        when(userRepository.findByEmailIgnoreCase("new-customer@example.com"))
                .thenReturn(Optional.empty());
        when(paymentRequestRepository.save(org.mockito.ArgumentMatchers.any(PaymentRequest.class)))
                .thenAnswer(invocation -> {
                    PaymentRequest request = invocation.getArgument(0);
                    request.setId(101L);
                    return request;
                });

        PaymentRequestResponse response = service.create(
                "10",
                new CreatePaymentRequest(
                        "new-customer@example.com", "Invoice", null,
                        new BigDecimal("25.50"), "USD", CommissionMode.DEDUCT_FROM_PAYOUT));

        assertEquals(101L, response.id());
        assertNull(response.customerId());
        assertEquals("new-customer@example.com", response.customerEmail());
        org.mockito.Mockito.verifyNoInteractions(notificationService);
    }

    @Test
    void registrationClaimsUnregisteredRequestsForMatchingCustomer() {
        User customer = user(20L, Role.CUSTOMER);
        PaymentRequest request = paymentRequest(user(10L, Role.BUSINESS_OWNER), null);
        request.setRecipientEmail("user20@example.com");
        when(paymentRequestRepository.findAllByCustomerIsNullAndRecipientEmailIgnoreCase(
                        "user20@example.com"))
                .thenReturn(java.util.List.of(request));

        service.attachPendingRequests(customer);

        assertEquals(customer, request.getCustomer());
        verify(paymentRequestRepository).saveAll(java.util.List.of(request));
        verify(notificationService).notifyCustomerOfNewPaymentRequest(customer, request);
    }

    @Test
    void customerCanAcceptOnlyTheirOwnPendingRequest() {
        User customer = user(20L, Role.CUSTOMER);
        PaymentRequest request = paymentRequest(user(10L, Role.BUSINESS_OWNER), customer);
        when(userRepository.findById(20L)).thenReturn(Optional.of(customer));
        when(paymentRequestRepository.findByIdForUpdate(100L)).thenReturn(Optional.of(request));
        when(paymentRequestRepository.save(request)).thenReturn(request);

        PaymentRequestResponse response = service.accept("20", 100L);

        assertEquals(PaymentRequestStatus.ACCEPTED, response.status());
        verify(paymentRequestRepository).save(request);
        verify(notificationService)
                .notifyBusinessOwnerOfResponse(request.getBusinessOwner(), customer, request);
    }

    @Test
    void customerDeclineNotifiesTheBusinessOwner() {
        User customer = user(20L, Role.CUSTOMER);
        PaymentRequest request = paymentRequest(user(10L, Role.BUSINESS_OWNER), customer);
        when(userRepository.findById(20L)).thenReturn(Optional.of(customer));
        when(paymentRequestRepository.findByIdForUpdate(100L)).thenReturn(Optional.of(request));
        when(paymentRequestRepository.save(request)).thenReturn(request);

        PaymentRequestResponse response = service.decline("20", 100L);

        assertEquals(PaymentRequestStatus.DECLINED, response.status());
        verify(notificationService)
                .notifyBusinessOwnerOfResponse(request.getBusinessOwner(), customer, request);
    }

    @Test
    void customerCannotAccessAnotherUsersPaymentRequest() {
        User customer = user(21L, Role.CUSTOMER);
        PaymentRequest request = paymentRequest(
                user(10L, Role.BUSINESS_OWNER), user(20L, Role.CUSTOMER));
        when(userRepository.findById(21L)).thenReturn(Optional.of(customer));
        when(paymentRequestRepository.findById(100L)).thenReturn(Optional.of(request));

        assertThrows(PaymentRequestNotFoundException.class, () -> service.getById("21", 100L));
    }

    @Test
    void cannotChangeARequestAfterItLeavesPendingState() {
        User businessOwner = user(10L, Role.BUSINESS_OWNER);
        PaymentRequest request = paymentRequest(businessOwner, user(20L, Role.CUSTOMER));
        request.setStatus(PaymentRequestStatus.ACCEPTED);
        when(userRepository.findById(10L)).thenReturn(Optional.of(businessOwner));
        when(paymentRequestRepository.findByIdForUpdate(100L)).thenReturn(Optional.of(request));

        assertThrows(
                InvalidPaymentRequestStateException.class,
                () -> service.cancel("10", 100L));
    }

    @Test
    void businessOwnerCannotCreateRequestForAnotherBusinessOwner() {
        User businessOwner = user(10L, Role.BUSINESS_OWNER);
        User otherBusinessOwner = user(20L, Role.BUSINESS_OWNER);
        when(userRepository.findById(10L)).thenReturn(Optional.of(businessOwner));
        when(userRepository.findByEmailIgnoreCase("user20@example.com"))
                .thenReturn(Optional.of(otherBusinessOwner));

        assertThrows(
                PaymentRequestNotFoundException.class,
                () -> service.create(
                        "10",
                        new CreatePaymentRequest(
                                "user20@example.com", "Invoice", null,
                                new BigDecimal("1.00"), "USD", CommissionMode.DEDUCT_FROM_PAYOUT)));
    }

    @Test
    void customerCannotUseBusinessOwnerOperations() {
        when(userRepository.findById(20L))
                .thenReturn(Optional.of(user(20L, Role.CUSTOMER)));

        assertThrows(AccessDeniedException.class, () -> service.getSent("20"));
    }

    private User user(Long id, Role role) {
        User user = new User();
        user.setId(id);
        user.setRole(role);
        user.setEmail("user" + id + "@example.com");
        return user;
    }

    private PaymentRequest paymentRequest(User businessOwner, User customer) {
        PaymentRequest request = new PaymentRequest();
        request.setId(100L);
        request.setBusinessOwner(businessOwner);
        request.setCustomer(customer);
        request.setTitle("Invoice");
        request.setAmount(new BigDecimal("25.50"));
        request.setCurrency("USD");
        request.setStatus(PaymentRequestStatus.PENDING);
        return request;
    }
}
