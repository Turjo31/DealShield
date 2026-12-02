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
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PaymentRequestService {

    private final PaymentRequestRepository paymentRequestRepository;
    private final UserRepository userRepository;

    public PaymentRequestService(
            PaymentRequestRepository paymentRequestRepository,
            UserRepository userRepository) {
        this.paymentRequestRepository = paymentRequestRepository;
        this.userRepository = userRepository;
    }

    @Transactional
    public PaymentRequestResponse create(String authenticatedSubject, CreatePaymentRequest request) {
        User businessOwner = findActor(authenticatedSubject, Role.BUSINESS_OWNER);
        User customer = userRepository.findById(request.customerId())
                .filter(user -> user.getRole() == Role.CUSTOMER)
                .orElseThrow(() -> new PaymentRequestNotFoundException("Customer not found"));

        PaymentRequest paymentRequest = new PaymentRequest();
        paymentRequest.setBusinessOwner(businessOwner);
        paymentRequest.setCustomer(customer);
        paymentRequest.setTitle(request.title().trim());
        paymentRequest.setDescription(request.description());
        paymentRequest.setAmount(request.amount());
        paymentRequest.setCurrency(request.currency());
        paymentRequest.setStatus(PaymentRequestStatus.PENDING);
        return toResponse(paymentRequestRepository.save(paymentRequest));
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
        return toResponse(paymentRequestRepository.save(paymentRequest));
    }

    @Transactional
    public PaymentRequestResponse decline(String authenticatedSubject, Long requestId) {
        User customer = findActor(authenticatedSubject, Role.CUSTOMER);
        PaymentRequest paymentRequest = findForUpdateAndAuthorize(requestId, customer);
        requirePending(paymentRequest);
        paymentRequest.setStatus(PaymentRequestStatus.DECLINED);
        return toResponse(paymentRequestRepository.save(paymentRequest));
    }

    @Transactional
    public PaymentRequestResponse cancel(String authenticatedSubject, Long requestId) {
        User businessOwner = findActor(authenticatedSubject, Role.BUSINESS_OWNER);
        PaymentRequest paymentRequest = findForUpdateAndAuthorize(requestId, businessOwner);
        requirePending(paymentRequest);
        paymentRequest.setStatus(PaymentRequestStatus.CANCELLED);
        return toResponse(paymentRequestRepository.save(paymentRequest));
    }

    private PaymentRequest findForUpdateAndAuthorize(Long requestId, User actor) {
        return paymentRequestRepository.findByIdForUpdate(requestId)
                .filter(request -> belongsTo(request, actor))
                .orElseThrow(PaymentRequestNotFoundException::new);
    }

    private boolean belongsTo(PaymentRequest paymentRequest, User actor) {
        return paymentRequest.getBusinessOwner().getId().equals(actor.getId())
                || paymentRequest.getCustomer().getId().equals(actor.getId());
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
        return new PaymentRequestResponse(
                paymentRequest.getId(),
                paymentRequest.getBusinessOwner().getId(),
                paymentRequest.getCustomer().getId(),
                paymentRequest.getTitle(),
                paymentRequest.getDescription(),
                paymentRequest.getAmount(),
                paymentRequest.getCurrency(),
                paymentRequest.getStatus(),
                paymentRequest.getCreatedAt(),
                paymentRequest.getUpdatedAt());
    }
}
