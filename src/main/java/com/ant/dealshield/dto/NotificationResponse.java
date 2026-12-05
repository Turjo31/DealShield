package com.ant.dealshield.dto;

import com.ant.dealshield.enums.NotificationType;
import java.time.LocalDateTime;

public record NotificationResponse(
        Long id,
        NotificationType type,
        String title,
        String message,
        Long paymentRequestId,
        LocalDateTime createdAt,
        LocalDateTime readAt) {
}
