package com.ant.dealshield.controller;

import com.ant.dealshield.dto.CreateTransactionRequest;
import com.ant.dealshield.dto.TransactionResponse;
import com.ant.dealshield.exception.InvalidTransactionRequestException;
import com.ant.dealshield.exception.InvalidTransactionStateException;
import com.ant.dealshield.exception.PaymentGatewayUnavailableException;
import com.ant.dealshield.exception.PaymentRequestNotFoundException;
import com.ant.dealshield.exception.TransactionNotFoundException;
import com.ant.dealshield.service.TransactionCreationResult;
import com.ant.dealshield.service.TransactionService;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

@RestController
@RequestMapping("/api")
public class TransactionController {

    private final TransactionService transactionService;

    public TransactionController(TransactionService transactionService) {
        this.transactionService = transactionService;
    }

    @PostMapping("/payment-requests/{paymentRequestId}/transactions")
    public ResponseEntity<TransactionResponse> create(
            @PathVariable Long paymentRequestId,
            @RequestHeader("Idempotency-Key") String idempotencyKey,
            @Valid @RequestBody CreateTransactionRequest paymentDetails,
            Authentication authentication) {
        TransactionCreationResult result = transactionService.create(
                authentication.getName(), paymentRequestId, idempotencyKey, paymentDetails);
        URI location = ServletUriComponentsBuilder.fromCurrentContextPath()
                .path("/api/transactions/{transactionId}")
                .buildAndExpand(result.transaction().id())
                .toUri();
        return ResponseEntity.status(result.created() ? HttpStatus.CREATED : HttpStatus.OK)
                .location(location)
                .body(result.transaction());
    }

    @GetMapping("/transactions/{transactionId}")
    public TransactionResponse getById(
            @PathVariable Long transactionId,
            Authentication authentication) {
        return transactionService.getById(authentication.getName(), transactionId);
    }

    @GetMapping("/transactions")
    public List<TransactionResponse> getForCustomer(Authentication authentication) {
        return transactionService.getForCustomer(authentication.getName());
    }

    @PostMapping("/payment-requests/{paymentRequestId}/release")
    public TransactionResponse releaseEscrow(
            @PathVariable Long paymentRequestId,
            Authentication authentication) {
        return transactionService.releaseEscrow(
                authentication.getName(), paymentRequestId);
    }

    @GetMapping("/payment-requests/{paymentRequestId}/transactions")
    public List<TransactionResponse> getForPaymentRequest(
            @PathVariable Long paymentRequestId,
            Authentication authentication) {
        return transactionService.getForPaymentRequest(
                authentication.getName(), paymentRequestId);
    }

    @ExceptionHandler({PaymentRequestNotFoundException.class, TransactionNotFoundException.class})
    public ResponseEntity<ProblemDetail> handleNotFound(RuntimeException exception) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.NOT_FOUND, exception.getMessage());
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(problem);
    }

    @ExceptionHandler(InvalidTransactionStateException.class)
    public ResponseEntity<ProblemDetail> handleInvalidState(
            InvalidTransactionStateException exception) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.CONFLICT, exception.getMessage());
        return ResponseEntity.status(HttpStatus.CONFLICT).body(problem);
    }

    @ExceptionHandler(InvalidTransactionRequestException.class)
    public ResponseEntity<ProblemDetail> handleInvalidRequest(
            InvalidTransactionRequestException exception) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.BAD_REQUEST, exception.getMessage());
        return ResponseEntity.badRequest().body(problem);
    }

    @ExceptionHandler(PaymentGatewayUnavailableException.class)
    public ResponseEntity<ProblemDetail> handleGatewayUnavailable(
            PaymentGatewayUnavailableException exception) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.SERVICE_UNAVAILABLE, exception.getMessage());
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(problem);
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ProblemDetail> handleValidationFailure(
            MethodArgumentNotValidException exception) {
        List<String> errors = exception.getBindingResult().getFieldErrors().stream()
                .map(error -> error.getField() + ": " + error.getDefaultMessage())
                .toList();
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.BAD_REQUEST, "Request validation failed");
        problem.setProperty("errors", errors);
        return ResponseEntity.badRequest().body(problem);
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ProblemDetail> handleAccessDenied() {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.FORBIDDEN, "Transaction access denied");
        return ResponseEntity.status(HttpStatus.FORBIDDEN).body(problem);
    }
}
