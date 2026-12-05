package com.ant.dealshield.service;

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
import java.util.List;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ChatService {

    private final ChatMessageRepository chatMessageRepository;
    private final PaymentRequestRepository paymentRequestRepository;
    private final UserRepository userRepository;

    public ChatService(
            ChatMessageRepository chatMessageRepository,
            PaymentRequestRepository paymentRequestRepository,
            UserRepository userRepository) {
        this.chatMessageRepository = chatMessageRepository;
        this.paymentRequestRepository = paymentRequestRepository;
        this.userRepository = userRepository;
    }

    @Transactional(readOnly = true)
    public List<ChatMessageResponse> getMessages(String authenticatedSubject, Long requestId) {
        User actor = findActor(authenticatedSubject);
        PaymentRequest paymentRequest = findRequestForParticipant(requestId, actor);
        requireCustomerIsRegistered(paymentRequest);
        return chatMessageRepository
                .findAllByPaymentRequestIdOrderByCreatedAtAscIdAsc(paymentRequest.getId())
                .stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional
    public ChatMessageResponse sendMessage(
            String authenticatedSubject, Long requestId, SendChatMessageRequest request) {
        User sender = findActor(authenticatedSubject);
        PaymentRequest paymentRequest = findRequestForParticipant(requestId, sender);
        requireCustomerIsRegistered(paymentRequest);

        ChatMessage message = new ChatMessage(
                paymentRequest, sender, request.content().trim());
        return toResponse(chatMessageRepository.save(message));
    }

    private PaymentRequest findRequestForParticipant(Long requestId, User actor) {
        return paymentRequestRepository.findById(requestId)
                .filter(request -> belongsTo(request, actor))
                .orElseThrow(PaymentRequestNotFoundException::new);
    }

    private boolean belongsTo(PaymentRequest paymentRequest, User actor) {
        return paymentRequest.getBusinessOwner().getId().equals(actor.getId())
                || (paymentRequest.getCustomer() != null
                        && paymentRequest.getCustomer().getId().equals(actor.getId()));
    }

    private User findActor(String authenticatedSubject) {
        if (authenticatedSubject == null || authenticatedSubject.isBlank()) {
            throw new AccessDeniedException("Chat access denied");
        }

        final long userId;
        try {
            userId = Long.parseLong(authenticatedSubject);
        } catch (NumberFormatException exception) {
            throw new AccessDeniedException("Chat access denied");
        }

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new AccessDeniedException("Chat access denied"));
        if (user.getRole() != Role.CUSTOMER && user.getRole() != Role.BUSINESS_OWNER) {
            throw new AccessDeniedException("Chat access denied");
        }
        return user;
    }

    private ChatMessageResponse toResponse(ChatMessage message) {
        User sender = message.getSender();
        return new ChatMessageResponse(
                message.getId(),
                message.getPaymentRequest().getId(),
                sender.getId(),
                sender.getName(),
                sender.getRole(),
                message.getContent(),
                message.getCreatedAt());
    }

    private void requireCustomerIsRegistered(PaymentRequest paymentRequest) {
        if (paymentRequest.getCustomer() == null) {
            throw new InvalidPaymentRequestStateException(
                    "Chat is available after the customer registers");
        }
    }
}
