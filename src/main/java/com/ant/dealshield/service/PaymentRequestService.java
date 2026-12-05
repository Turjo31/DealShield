package com.ant.dealshield.service;

import com.ant.dealshield.dto.CreatePaymentRequest;
import com.ant.dealshield.dto.PaymentRequestResponse;
import com.ant.dealshield.entity.PaymentRequest;
import com.ant.dealshield.entity.User;
import com.ant.dealshield.enums.PaymentRequestStatus;
import com.ant.dealshield.enums.Role;
import com.ant.dealshield.exception.InvalidPaymentRequestStateException;
import com.ant.dealshield.exception.PaymentRequestNotFoundException;
import com.ant.dealshield.repository.PaymentRequestRepository;
import com.ant.dealshield.repository.UserRepository;
import java.util.List;
import java.util.Optional;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PaymentRequestService {

    private final PaymentRequestRepository paymentRequestRepository;
    private final UserRepository userRepository;
    private final NotificationService notificationService;

    public PaymentRequestService(
            PaymentRequestRepository paymentRequestRepository,
            UserRepository userRepository,
            NotificationService notificationService) {
        this.paymentRequestRepository = paymentRequestRepository;
        this.userRepository = userRepository;
        this.notificationService = notificationService;
    }

    @Transactional
    public PaymentRequestResponse create(String authenticatedSubject, CreatePaymentRequest request) {
        User businessOwner = findActor(authenticatedSubject, Role.BUSINESS_OWNER);
        String recipientEmail = EmailAddressNormalizer.normalize(request.customerEmail());
        Optional<User> recipient = userRepository.findByEmailIgnoreCase(recipientEmail);
        if (recipient.isPresent() && recipient.get().getRole() != Role.CUSTOMER) {
            throw new PaymentRequestNotFoundException("Customer not found");
        }
        User customer = recipient.orElse(null);

        PaymentRequest paymentRequest = new PaymentRequest();
        paymentRequest.setBusinessOwner(businessOwner);
        paymentRequest.setCustomer(customer);
        paymentRequest.setRecipientEmail(recipientEmail);
        paymentRequest.setTitle(request.title().trim());
        paymentRequest.setDescription(request.description());
        paymentRequest.setAmount(request.amount());
        paymentRequest.setCurrency(request.currency());
        paymentRequest.setCommissionMode(request.commissionMode());
        paymentRequest.setStatus(PaymentRequestStatus.PENDING);
        PaymentRequest savedRequest = paymentRequestRepository.save(paymentRequest);
        if (customer != null) {
            notificationService.notifyCustomerOfNewPaymentRequest(customer, savedRequest);
        }
        return toResponse(savedRequest);
    }

    @Transactional(readOnly = true)
    public List<PaymentRequestResponse> getSent(String authenticatedSubject) {
        User businessOwner = findActor(authenticatedSubject, Role.BUSINESS_OWNER);
        return paymentRequestRepository
                .findAllByBusinessOwnerIdOrderByCreatedAtDesc(businessOwner.getId()).stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<PaymentRequestResponse> getReceived(String authenticatedSubject) {
        User customer = findActor(authenticatedSubject, Role.CUSTOMER);
        return paymentRequestRepository
                .findAllByCustomerIdOrderByCreatedAtDesc(customer.getId()).stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public PaymentRequestResponse getById(String authenticatedSubject, Long requestId) {
        User actor = findActor(authenticatedSubject, null);
        PaymentRequest paymentRequest = paymentRequestRepository.findById(requestId)
                .filter(request -> belongsTo(request, actor))
                .orElseThrow(PaymentRequestNotFoundException::new);
        return toResponse(paymentRequest);
    }

    @Transactional
    public PaymentRequestResponse accept(String authenticatedSubject, Long requestId) {
        User customer = findActor(authenticatedSubject, Role.CUSTOMER);
        PaymentRequest paymentRequest = findForUpdateAndAuthorize(requestId, customer);
        requirePending(paymentRequest);
        paymentRequest.setStatus(PaymentRequestStatus.ACCEPTED);
        PaymentRequest savedRequest = paymentRequestRepository.save(paymentRequest);
        notificationService.notifyBusinessOwnerOfResponse(
                savedRequest.getBusinessOwner(), customer, savedRequest);
        return toResponse(savedRequest);
    }

    @Transactional
    public PaymentRequestResponse decline(String authenticatedSubject, Long requestId) {
        User customer = findActor(authenticatedSubject, Role.CUSTOMER);
        PaymentRequest paymentRequest = findForUpdateAndAuthorize(requestId, customer);
        requirePending(paymentRequest);
        paymentRequest.setStatus(PaymentRequestStatus.DECLINED);
        PaymentRequest savedRequest = paymentRequestRepository.save(paymentRequest);
        notificationService.notifyBusinessOwnerOfResponse(
                savedRequest.getBusinessOwner(), customer, savedRequest);
        return toResponse(savedRequest);
    }

    @Transactional
    public PaymentRequestResponse cancel(String authenticatedSubject, Long requestId) {
        User businessOwner = findActor(authenticatedSubject, Role.BUSINESS_OWNER);
        PaymentRequest paymentRequest = findForUpdateAndAuthorize(requestId, businessOwner);
        requirePending(paymentRequest);
        paymentRequest.setStatus(PaymentRequestStatus.CANCELLED);
        return toResponse(paymentRequestRepository.save(paymentRequest));
    }

    @Transactional
    public PaymentRequestResponse markDelivered(String authenticatedSubject, Long requestId) {
        User businessOwner = findActor(authenticatedSubject, Role.BUSINESS_OWNER);
        PaymentRequest paymentRequest = findForUpdateAndAuthorize(requestId, businessOwner);
        if (paymentRequest.getStatus() == PaymentRequestStatus.DELIVERED) {
            return toResponse(paymentRequest);
        }
        if (paymentRequest.getStatus() != PaymentRequestStatus.ESCROWED) {
            throw new InvalidPaymentRequestStateException(
                    "Only escrowed requests can be marked as delivered");
        }
        paymentRequest.setStatus(PaymentRequestStatus.DELIVERED);
        return toResponse(paymentRequestRepository.save(paymentRequest));
    }

    @Transactional
    public void attachPendingRequests(User customer) {
        if (customer.getRole() != Role.CUSTOMER) {
            return;
        }
        List<PaymentRequest> unclaimedRequests =
                paymentRequestRepository.findAllByCustomerIsNullAndRecipientEmailIgnoreCase(
                        customer.getEmail());
        if (unclaimedRequests.isEmpty()) {
            return;
        }
        unclaimedRequests.forEach(request -> request.setCustomer(customer));
        paymentRequestRepository.saveAll(unclaimedRequests);
        unclaimedRequests.stream()
                .filter(request -> request.getStatus() == PaymentRequestStatus.PENDING)
                .forEach(request ->
                        notificationService.notifyCustomerOfNewPaymentRequest(customer, request));
    }

    private PaymentRequest findForUpdateAndAuthorize(Long requestId, User actor) {
        return paymentRequestRepository.findByIdForUpdate(requestId)
                .filter(request -> belongsTo(request, actor))
                .orElseThrow(PaymentRequestNotFoundException::new);
    }

    private boolean belongsTo(PaymentRequest paymentRequest, User actor) {
        return paymentRequest.getBusinessOwner().getId().equals(actor.getId())
                || (paymentRequest.getCustomer() != null
                        && paymentRequest.getCustomer().getId().equals(actor.getId()));
    }

    private void requirePending(PaymentRequest paymentRequest) {
        if (paymentRequest.getStatus() != PaymentRequestStatus.PENDING) {
            throw new InvalidPaymentRequestStateException(
                    "Only pending payment requests can be updated");
        }
    }

    private User findActor(String authenticatedSubject, Role requiredRole) {
        if (authenticatedSubject == null || authenticatedSubject.isBlank()) {
            throw new AccessDeniedException("Payment request access denied");
        }

        final long userId;
        try {
            userId = Long.parseLong(authenticatedSubject);
        } catch (NumberFormatException exception) {
            throw new AccessDeniedException("Payment request access denied");
        }

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new AccessDeniedException("Payment request access denied"));
        if (requiredRole != null && user.getRole() != requiredRole) {
            throw new AccessDeniedException("Payment request access denied");
        }
        if (requiredRole == null
                && user.getRole() != Role.CUSTOMER
                && user.getRole() != Role.BUSINESS_OWNER) {
            throw new AccessDeniedException("Payment request access denied");
        }
        return user;
    }

    private PaymentRequestResponse toResponse(PaymentRequest paymentRequest) {
        User customer = paymentRequest.getCustomer();
        User businessOwner = paymentRequest.getBusinessOwner();
        String customerEmail = paymentRequest.getRecipientEmail();
        if (customerEmail == null && customer != null) {
            customerEmail = customer.getEmail();
        }
        return new PaymentRequestResponse(
                paymentRequest.getId(),
                businessOwner.getId(),
                businessOwner.getName(),
                businessOwner.getEmail(),
                customer == null ? null : customer.getId(),
                customerEmail,
                paymentRequest.getTitle(),
                paymentRequest.getDescription(),
                paymentRequest.getAmount(),
                paymentRequest.getCurrency(),
                paymentRequest.getCommissionMode(),
                paymentRequest.getStatus(),
                paymentRequest.getCreatedAt(),
                paymentRequest.getUpdatedAt());
    }
}
