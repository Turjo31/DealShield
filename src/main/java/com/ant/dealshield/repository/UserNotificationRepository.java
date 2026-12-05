package com.ant.dealshield.repository;

import com.ant.dealshield.entity.UserNotification;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UserNotificationRepository extends JpaRepository<UserNotification, Long> {

    List<UserNotification> findAllByRecipientIdOrderByCreatedAtDesc(Long recipientId);

    List<UserNotification> findAllByRecipientIdAndReadAtIsNull(Long recipientId);

    Optional<UserNotification> findByIdAndRecipientId(Long id, Long recipientId);

    long countByRecipientIdAndReadAtIsNull(Long recipientId);
}
