package com.ant.dealshield.repository;

import com.ant.dealshield.entity.Transaction;
import com.ant.dealshield.enums.TransactionStatus;
import jakarta.persistence.LockModeType;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TransactionRepository extends JpaRepository<Transaction, Long> {

    List<Transaction> findAllByPaymentRequestIdOrderByCreatedAtDesc(Long paymentRequestId);

    List<Transaction> findAllByPaymentRequest_Customer_IdOrderByCreatedAtDesc(Long customerId);

    Optional<Transaction> findFirstByPaymentRequestIdAndStatusOrderByCreatedAtDesc(
            Long paymentRequestId, TransactionStatus status);

    Optional<Transaction> findByPaymentRequestIdAndIdempotencyKey(
            Long paymentRequestId, String idempotencyKey);

    boolean existsByPaymentRequestIdAndStatusIn(
            Long paymentRequestId, Collection<TransactionStatus> statuses);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select transaction from Transaction transaction where transaction.id = :id")
    Optional<Transaction> findByIdForUpdate(@Param("id") Long id);
}
