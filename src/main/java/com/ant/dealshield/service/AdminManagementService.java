package com.ant.dealshield.service;

import com.ant.dealshield.dto.AdminPaymentRequestResponse;
import com.ant.dealshield.dto.AdminTransactionResponse;
import com.ant.dealshield.dto.AdminUserResponse;
import com.ant.dealshield.entity.PaymentRequest;
import com.ant.dealshield.entity.Transaction;
import com.ant.dealshield.entity.User;
import com.ant.dealshield.repository.PaymentRequestRepository;
import com.ant.dealshield.repository.TransactionRepository;
import com.ant.dealshield.repository.UserRepository;
import java.util.List;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AdminManagementService {

    private static final Sort CREATED_AT_DESCENDING =
            Sort.by(Sort.Direction.DESC, "createdAt");

    private final UserRepository userRepository;
    private final PaymentRequestRepository paymentRequestRepository;
    private final TransactionRepository transactionRepository;

    public AdminManagementService(
            UserRepository userRepository,
            PaymentRequestRepository paymentRequestRepository,
            TransactionRepository transactionRepository) {
        this.userRepository = userRepository;
        this.paymentRequestRepository = paymentRequestRepository;
        this.transactionRepository = transactionRepository;
    }

    @Transactional(readOnly = true)
    public List<AdminUserResponse> getUsers() {
        return userRepository.findAll(CREATED_AT_DESCENDING).stream()
                .map(this::toUserResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<AdminPaymentRequestResponse> getPaymentRequests() {
        return paymentRequestRepository.findAll(CREATED_AT_DESCENDING).stream()
                .map(this::toPaymentRequestResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<AdminTransactionResponse> getTransactions() {
        return transactionRepository.findAll(CREATED_AT_DESCENDING).stream()
                .map(this::toTransactionResponse)
                .toList();
    }

    private AdminUserResponse toUserResponse(User user) {
        return new AdminUserResponse(
                user.getId(),
                user.getName(),
                user.getEmail(),
                user.getRole(),
                user.getCreatedAt());
    }

    private AdminPaymentRequestResponse toPaymentRequestResponse(
            PaymentRequest paymentRequest) {
        User businessOwner = paymentRequest.getBusinessOwner();
        User customer = paymentRequest.getCustomer();
        String customerEmail = paymentRequest.getRecipientEmail();
        if (customerEmail == null && customer != null) {
            customerEmail = customer.getEmail();
        }
        return new AdminPaymentRequestResponse(
                paymentRequest.getId(),
                paymentRequest.getTitle(),
                paymentRequest.getDescription(),
                paymentRequest.getAmount(),
                paymentRequest.getCurrency(),
                paymentRequest.getCommissionMode(),
                paymentRequest.getStatus(),
                businessOwner.getId(),
                businessOwner.getName(),
                businessOwner.getEmail(),
                customer == null ? null : customer.getId(),
                customer == null ? null : customer.getName(),
                customerEmail,
                paymentRequest.getCreatedAt(),
                paymentRequest.getUpdatedAt());
    }

    private AdminTransactionResponse toTransactionResponse(Transaction transaction) {
        PaymentRequest paymentRequest = transaction.getPaymentRequest();
        User businessOwner = paymentRequest.getBusinessOwner();
        User customer = paymentRequest.getCustomer();
        return new AdminTransactionResponse(
                transaction.getId(),
                paymentRequest.getId(),
                transaction.getAmount(),
                transaction.getCommissionAmount(),
                transaction.getCustomerChargeAmount(),
                transaction.getOwnerPayoutAmount(),
                transaction.getCommissionMode(),
                transaction.getCurrency(),
                transaction.getPaymentMethod(),
                transaction.getStatus(),
                Boolean.TRUE.equals(transaction.getSimulated()),
                customer.getId(),
                customer.getEmail(),
                businessOwner.getId(),
                businessOwner.getEmail(),
                transaction.getCreatedAt(),
                transaction.getUpdatedAt());
    }
}
