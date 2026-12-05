package com.ant.dealshield.repository;

import com.ant.dealshield.entity.PaymentRequest;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PaymentRequestRepository extends JpaRepository<PaymentRequest, Long> {

    List<PaymentRequest> findAllByBusinessOwnerIdOrderByCreatedAtDesc(Long businessOwnerId);

    List<PaymentRequest> findAllByCustomerIdOrderByCreatedAtDesc(Long customerId);

    List<PaymentRequest> findAllByCustomerIsNullAndRecipientEmailIgnoreCase(String recipientEmail);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select paymentRequest from PaymentRequest paymentRequest where paymentRequest.id = :id")
    Optional<PaymentRequest> findByIdForUpdate(@Param("id") Long id);
}
