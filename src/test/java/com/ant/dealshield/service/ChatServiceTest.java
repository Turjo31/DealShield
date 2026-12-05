package com.ant.dealshield.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ant.dealshield.dto.ChatMessageResponse;
import com.ant.dealshield.dto.SendChatMessageRequest;
import com.ant.dealshield.entity.ChatMessage;
import com.ant.dealshield.entity.PaymentRequest;
import com.ant.dealshield.entity.User;
import com.ant.dealshield.enums.Role;
import com.ant.dealshield.exception.InvalidPaymentRequestStateException;
import com.ant.dealshield.exception.PaymentRequestNotFoundException;
import com.ant.dealshield.repository.ChatMessageRepository;
import com.ant.dealshield.repository.PaymentRequestRepository;
import com.ant.dealshield.repository.UserRepository;
import java.time.LocalDateTime;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

class ChatServiceTest {

    private final ChatMessageRepository chatMessageRepository = mock(ChatMessageRepository.class);
    private final PaymentRequestRepository paymentRequestRepository =
            mock(PaymentRequestRepository.class);
    private final UserRepository userRepository = mock(UserRepository.class);
    private final ChatService service =
            new ChatService(chatMessageRepository, paymentRequestRepository, userRepository);

    @Test
    void participantCanSendTrimmedMessageToPaymentRequestConversation() {
        User owner = user(10L, "Owner", Role.BUSINESS_OWNER);
        PaymentRequest request = paymentRequest(owner, user(20L, "Customer", Role.CUSTOMER));
        when(userRepository.findById(10L)).thenReturn(Optional.of(owner));
        when(paymentRequestRepository.findById(50L)).thenReturn(Optional.of(request));
        when(chatMessageRepository.save(any(ChatMessage.class))).thenAnswer(invocation -> {
            ChatMessage message = invocation.getArgument(0);
            ReflectionTestUtils.setField(message, "id", 100L);
            ReflectionTestUtils.setField(message, "createdAt", LocalDateTime.now());
            return message;
        });

        ChatMessageResponse response = service.sendMessage(
                "10", 50L, new SendChatMessageRequest("  Delivery is ready.  "));

        assertEquals(100L, response.id());
        assertEquals(50L, response.paymentRequestId());
        assertEquals(10L, response.senderId());
        assertEquals(Role.BUSINESS_OWNER, response.senderRole());
        assertEquals("Delivery is ready.", response.content());
    }

    @Test
    void nonParticipantCannotReadConversation() {
        User otherCustomer = user(30L, "Other customer", Role.CUSTOMER);
        PaymentRequest request =
                paymentRequest(user(10L, "Owner", Role.BUSINESS_OWNER),
                        user(20L, "Customer", Role.CUSTOMER));
        when(userRepository.findById(30L)).thenReturn(Optional.of(otherCustomer));
        when(paymentRequestRepository.findById(50L)).thenReturn(Optional.of(request));

        assertThrows(
                PaymentRequestNotFoundException.class,
                () -> service.getMessages("30", 50L));
        verify(chatMessageRepository, never())
                .findAllByPaymentRequestIdOrderByCreatedAtAscIdAsc(50L);
    }

    @Test
    void chatIsUnavailableUntilCustomerRegisters() {
        User owner = user(10L, "Owner", Role.BUSINESS_OWNER);
        PaymentRequest request = paymentRequest(owner, null);
        when(userRepository.findById(10L)).thenReturn(Optional.of(owner));
        when(paymentRequestRepository.findById(50L)).thenReturn(Optional.of(request));

        assertThrows(
                InvalidPaymentRequestStateException.class,
                () -> service.getMessages("10", 50L));
    }

    private User user(Long id, String name, Role role) {
        User user = new User();
        user.setId(id);
        user.setName(name);
        user.setRole(role);
        return user;
    }

    private PaymentRequest paymentRequest(User owner, User customer) {
        PaymentRequest request = new PaymentRequest();
        request.setId(50L);
        request.setBusinessOwner(owner);
        request.setCustomer(customer);
        return request;
    }
}
