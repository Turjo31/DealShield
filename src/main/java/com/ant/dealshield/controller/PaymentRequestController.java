package com.ant.dealshield.controller;

import com.ant.dealshield.dto.CreatePaymentRequest;
import com.ant.dealshield.dto.PaymentRequestResponse;
import com.ant.dealshield.exception.InvalidPaymentRequestStateException;
import com.ant.dealshield.exception.PaymentRequestNotFoundException;
import com.ant.dealshield.service.PaymentRequestService;
import jakarta.validation.Valid;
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
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/payment-requests")
public class PaymentRequestController {

    private final PaymentRequestService paymentRequestService;

    public PaymentRequestController(PaymentRequestService paymentRequestService) {
        this.paymentRequestService = paymentRequestService;
    }

    @PostMapping
    public ResponseEntity<PaymentRequestResponse> create(
            @Valid @RequestBody CreatePaymentRequest request,
            Authentication authentication) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(paymentRequestService.create(authentication.getName(), request));
    }

    @GetMapping("/sent")
    public List<PaymentRequestResponse> getSent(Authentication authentication) {
        return paymentRequestService.getSent(authentication.getName());
    }

    @GetMapping("/received")
    public List<PaymentRequestResponse> getReceived(Authentication authentication) {
        return paymentRequestService.getReceived(authentication.getName());
    }

    @GetMapping("/{requestId}")
    public PaymentRequestResponse getById(
            @PathVariable Long requestId,
            Authentication authentication) {
        return paymentRequestService.getById(authentication.getName(), requestId);
    }

    @PostMapping("/{requestId}/accept")
    public PaymentRequestResponse accept(
            @PathVariable Long requestId,
            Authentication authentication) {
        return paymentRequestService.accept(authentication.getName(), requestId);
    }

    @PostMapping("/{requestId}/decline")
    public PaymentRequestResponse decline(
            @PathVariable Long requestId,
            Authentication authentication) {
        return paymentRequestService.decline(authentication.getName(), requestId);
    }

    @PostMapping("/{requestId}/cancel")
    public PaymentRequestResponse cancel(
            @PathVariable Long requestId,
            Authentication authentication) {
        return paymentRequestService.cancel(authentication.getName(), requestId);
    }

    @PostMapping("/{requestId}/deliver")
    public PaymentRequestResponse markDelivered(
            @PathVariable Long requestId,
            Authentication authentication) {
        return paymentRequestService.markDelivered(authentication.getName(), requestId);
    }

    @ExceptionHandler(PaymentRequestNotFoundException.class)
    public ResponseEntity<ProblemDetail> handleNotFound(PaymentRequestNotFoundException exception) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.NOT_FOUND, exception.getMessage());
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(problem);
    }

    @ExceptionHandler(InvalidPaymentRequestStateException.class)
    public ResponseEntity<ProblemDetail> handleInvalidState(
            InvalidPaymentRequestStateException exception) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.CONFLICT, exception.getMessage());
        return ResponseEntity.status(HttpStatus.CONFLICT).body(problem);
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ProblemDetail> handleAccessDenied() {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.FORBIDDEN, "Payment request access denied");
        return ResponseEntity.status(HttpStatus.FORBIDDEN).body(problem);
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
}
