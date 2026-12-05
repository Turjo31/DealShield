package com.ant.dealshield.entity;

import com.ant.dealshield.enums.CommissionMode;
import com.ant.dealshield.enums.PaymentMethod;
import com.ant.dealshield.enums.TransactionStatus;
import com.ant.dealshield.exception.InvalidTransactionStateException;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(
        name = "transactions",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_transactions_request_idempotency",
                columnNames = {"payment_request_id", "idempotency_key"}))
@Getter
@NoArgsConstructor
public class Transaction {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "payment_request_id", nullable = false)
    private PaymentRequest paymentRequest;

    @Column(nullable = false, precision = 14, scale = 2)
    private BigDecimal amount;

    @Column(name = "commission_amount", precision = 14, scale = 2)
    private BigDecimal commissionAmount;

    @Column(name = "customer_charge_amount", precision = 14, scale = 2)
    private BigDecimal customerChargeAmount;

    @Column(name = "owner_payout_amount", precision = 14, scale = 2)
    private BigDecimal ownerPayoutAmount;

    @Enumerated(EnumType.STRING)
    @Column(name = "commission_mode", length = 32)
    private CommissionMode commissionMode;

    @Column(nullable = false, length = 3)
    private String currency;

    @Enumerated(EnumType.STRING)
    @Column(name = "payment_method", length = 16)
    private PaymentMethod paymentMethod;

    @Column(name = "provider_reference", length = 128)
    private String providerReference;

    @Column(name = "simulated")
    private Boolean simulated = Boolean.FALSE;

    @Column(name = "idempotency_key", nullable = false, length = 128)
    private String idempotencyKey;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private TransactionStatus status;

    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(nullable = false)
    private LocalDateTime updatedAt;

    public Transaction(
            PaymentRequest paymentRequest, PaymentMethod paymentMethod, String idempotencyKey) {
        this.paymentRequest = paymentRequest;
        this.amount = paymentRequest.getAmount();
        this.commissionMode = paymentRequest.getCommissionMode();
        this.commissionAmount = amount
                .multiply(new BigDecimal("0.04"))
                .setScale(2, RoundingMode.HALF_UP);
        if (commissionMode == CommissionMode.ADD_TO_CUSTOMER) {
            this.customerChargeAmount = amount.add(commissionAmount);
            this.ownerPayoutAmount = amount;
        } else {
            this.customerChargeAmount = amount;
            this.ownerPayoutAmount = amount.subtract(commissionAmount);
        }
        this.currency = paymentRequest.getCurrency();
        this.paymentMethod = paymentMethod;
        this.idempotencyKey = idempotencyKey;
        this.status = TransactionStatus.CREATED;
    }

    public void setProviderReference(String providerReference) {
        this.providerReference = providerReference;
    }

    public void setSimulated(boolean simulated) {
        this.simulated = simulated;
    }

    public void transitionTo(TransactionStatus nextStatus) {
        if (nextStatus == null || !status.canTransitionTo(nextStatus)) {
            throw new InvalidTransactionStateException(
                    "Transaction cannot transition from " + status + " to " + nextStatus);
        }
        status = nextStatus;
    }

    @PrePersist
    void setTimestampsBeforePersist() {
        LocalDateTime now = LocalDateTime.now();
        if (createdAt == null) {
            createdAt = now;
        }
        updatedAt = now;
    }

    @PreUpdate
    void updateTimestampBeforeUpdate() {
        updatedAt = LocalDateTime.now();
    }
}
