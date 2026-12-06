package com.ant.dealshield.dto;

import com.ant.dealshield.enums.Role;
import java.time.LocalDateTime;

public record ChatMessageResponse(
        Long id,
        Long paymentRequestId,
        Long senderId,
        String senderName,
        Role senderRole,
        String content,
        LocalDateTime createdAt) {
}
