package com.ant.dealshield.service;

import com.ant.dealshield.dto.NotificationListResponse;
import com.ant.dealshield.dto.NotificationResponse;
import com.ant.dealshield.entity.PaymentRequest;
import com.ant.dealshield.entity.User;
import com.ant.dealshield.entity.UserNotification;
import com.ant.dealshield.enums.NotificationType;
import com.ant.dealshield.enums.PaymentRequestStatus;
import com.ant.dealshield.enums.Role;
import com.ant.dealshield.exception.NotificationNotFoundException;
import com.ant.dealshield.repository.UserNotificationRepository;
import com.ant.dealshield.repository.UserRepository;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class NotificationService {

    private final UserNotificationRepository notificationRepository;
    private final UserRepository userRepository;

    public NotificationService(
            UserNotificationRepository notificationRepository,
            UserRepository userRepository) {
        this.notificationRepository = notificationRepository;
        this.userRepository = userRepository;
    }

    @Transactional
    public void notifyCustomerOfNewPaymentRequest(User customer, PaymentRequest paymentRequest) {
        create(
                customer,
                paymentRequest,
                NotificationType.PAYMENT_REQUEST_RECEIVED,
                "New payment request",
                paymentRequest.getBusinessOwner().getName()
                        + " sent you a payment request: " + paymentRequest.getTitle());
    }

    @Transactional
    public void notifyBusinessOwnerOfResponse(
            User businessOwner, User customer, PaymentRequest paymentRequest) {
        boolean accepted;
        if (paymentRequest.getStatus() == PaymentRequestStatus.ACCEPTED) {
            accepted = true;
        } else if (paymentRequest.getStatus() == PaymentRequestStatus.DECLINED) {
            accepted = false;
        } else {
            throw new IllegalArgumentException(
                    "Only accepted or declined requests can create response notifications");
        }

        String action = accepted ? "accepted" : "declined";
        create(
                businessOwner,
                paymentRequest,
                accepted
                        ? NotificationType.PAYMENT_REQUEST_ACCEPTED
                        : NotificationType.PAYMENT_REQUEST_DECLINED,
                accepted ? "Request accepted" : "Request declined",
                customer.getName() + " " + action + " your payment request: "
                        + paymentRequest.getTitle());
    }

    @Transactional(readOnly = true)
    public NotificationListResponse getForUser(String authenticatedSubject) {
        User recipient = findRecipient(authenticatedSubject);
        List<NotificationResponse> notifications = notificationRepository
                .findAllByRecipientIdOrderByCreatedAtDesc(recipient.getId()).stream()
                .map(this::toResponse)
                .toList();
        long unreadCount =
                notificationRepository.countByRecipientIdAndReadAtIsNull(recipient.getId());
        return new NotificationListResponse(notifications, unreadCount);
    }

    @Transactional
    public NotificationResponse markRead(String authenticatedSubject, Long notificationId) {
        User recipient = findRecipient(authenticatedSubject);
        UserNotification notification = notificationRepository
                .findByIdAndRecipientId(notificationId, recipient.getId())
                .orElseThrow(NotificationNotFoundException::new);
        if (notification.getReadAt() == null) {
            notification.setReadAt(LocalDateTime.now());
            notificationRepository.save(notification);
        }
        return toResponse(notification);
    }

    @Transactional
    public void markAllRead(String authenticatedSubject) {
        User recipient = findRecipient(authenticatedSubject);
        List<UserNotification> unread =
                notificationRepository.findAllByRecipientIdAndReadAtIsNull(recipient.getId());
        if (unread.isEmpty()) {
            return;
        }
        LocalDateTime readAt = LocalDateTime.now();
        unread.forEach(notification -> notification.setReadAt(readAt));
        notificationRepository.saveAll(unread);
    }

    private void create(
            User recipient,
            PaymentRequest paymentRequest,
            NotificationType type,
            String title,
            String message) {
        UserNotification notification = new UserNotification();
        notification.setRecipient(recipient);
        notification.setPaymentRequest(paymentRequest);
        notification.setType(type);
        notification.setTitle(title);
        notification.setMessage(message);
        notificationRepository.save(notification);
    }

    private User findRecipient(String authenticatedSubject) {
        if (authenticatedSubject == null || authenticatedSubject.isBlank()) {
            throw new AccessDeniedException("Notification access denied");
        }

        final long userId;
        try {
            userId = Long.parseLong(authenticatedSubject);
        } catch (NumberFormatException exception) {
            throw new AccessDeniedException("Notification access denied");
        }

        User recipient = userRepository.findById(userId)
                .orElseThrow(() -> new AccessDeniedException("Notification access denied"));
        if (recipient.getRole() != Role.CUSTOMER
                && recipient.getRole() != Role.BUSINESS_OWNER) {
            throw new AccessDeniedException("Notification access denied");
        }
        return recipient;
    }

    private NotificationResponse toResponse(UserNotification notification) {
        return new NotificationResponse(
                notification.getId(),
                notification.getType(),
                notification.getTitle(),
                notification.getMessage(),
                notification.getPaymentRequest().getId(),
                notification.getCreatedAt(),
                notification.getReadAt());
    }
}
