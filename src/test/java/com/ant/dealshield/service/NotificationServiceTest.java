package com.ant.dealshield.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ant.dealshield.dto.NotificationListResponse;
import com.ant.dealshield.dto.NotificationResponse;
import com.ant.dealshield.entity.PaymentRequest;
import com.ant.dealshield.entity.User;
import com.ant.dealshield.entity.UserNotification;
import com.ant.dealshield.enums.NotificationType;
import com.ant.dealshield.enums.Role;
import com.ant.dealshield.exception.NotificationNotFoundException;
import com.ant.dealshield.repository.UserNotificationRepository;
import com.ant.dealshield.repository.UserRepository;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;

class NotificationServiceTest {

    private final UserNotificationRepository notificationRepository =
            mock(UserNotificationRepository.class);
    private final UserRepository userRepository = mock(UserRepository.class);
    private final NotificationService service =
            new NotificationService(notificationRepository, userRepository);

    @Test
    void listsOnlyTheUsersNotificationsAndUnreadCount() {
        User customer = user(20L, Role.CUSTOMER);
        UserNotification notification = notification(customer, 100L);
        when(userRepository.findById(20L)).thenReturn(Optional.of(customer));
        when(notificationRepository.findAllByRecipientIdOrderByCreatedAtDesc(20L))
                .thenReturn(List.of(notification));
        when(notificationRepository.countByRecipientIdAndReadAtIsNull(20L)).thenReturn(1L);

        NotificationListResponse response = service.getForUser("20");

        assertEquals(1, response.notifications().size());
        assertEquals(1L, response.unreadCount());
        assertEquals(100L, response.notifications().getFirst().paymentRequestId());
        assertNull(response.notifications().getFirst().readAt());
    }

    @Test
    void marksNotificationReadOnlyForItsRecipient() {
        User customer = user(20L, Role.CUSTOMER);
        UserNotification notification = notification(customer, 100L);
        when(userRepository.findById(20L)).thenReturn(Optional.of(customer));
        when(notificationRepository.findByIdAndRecipientId(5L, 20L))
                .thenReturn(Optional.of(notification));
        when(notificationRepository.save(notification)).thenReturn(notification);

        NotificationResponse response = service.markRead("20", 5L);

        assertNotNull(response.readAt());
        verify(notificationRepository).save(notification);
    }

    @Test
    void cannotMarkAnotherUsersNotificationRead() {
        User customer = user(20L, Role.CUSTOMER);
        when(userRepository.findById(20L)).thenReturn(Optional.of(customer));
        when(notificationRepository.findByIdAndRecipientId(5L, 20L))
                .thenReturn(Optional.empty());

        assertThrows(
                NotificationNotFoundException.class,
                () -> service.markRead("20", 5L));
    }

    @Test
    void adminsCannotReadUserNotifications() {
        when(userRepository.findById(1L)).thenReturn(Optional.of(user(1L, Role.ADMIN)));

        assertThrows(AccessDeniedException.class, () -> service.getForUser("1"));
    }

    private User user(Long id, Role role) {
        User user = new User();
        user.setId(id);
        user.setRole(role);
        user.setName("User " + id);
        user.setEmail("user" + id + "@example.com");
        return user;
    }

    private UserNotification notification(User recipient, Long paymentRequestId) {
        PaymentRequest paymentRequest = new PaymentRequest();
        paymentRequest.setId(paymentRequestId);
        UserNotification notification = new UserNotification();
        notification.setId(5L);
        notification.setRecipient(recipient);
        notification.setPaymentRequest(paymentRequest);
        notification.setType(NotificationType.PAYMENT_REQUEST_RECEIVED);
        notification.setTitle("New payment request");
        notification.setMessage("A business owner sent a payment request.");
        return notification;
    }
}
