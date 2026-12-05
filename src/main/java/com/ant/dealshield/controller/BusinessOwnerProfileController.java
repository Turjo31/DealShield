package com.ant.dealshield.controller;

import com.ant.dealshield.dto.BusinessOwnerProfileResponse;
import com.ant.dealshield.dto.ChangePasswordRequest;
import com.ant.dealshield.dto.UpdateBusinessOwnerProfileRequest;
import com.ant.dealshield.exception.BusinessOwnerProfileNotFoundException;
import com.ant.dealshield.exception.EmailAlreadyExistsException;
import com.ant.dealshield.exception.IncorrectCurrentPasswordException;
import com.ant.dealshield.service.BusinessOwnerProfileService;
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
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/business-owner/profile")
public class BusinessOwnerProfileController {

    private final BusinessOwnerProfileService businessOwnerProfileService;

    public BusinessOwnerProfileController(BusinessOwnerProfileService businessOwnerProfileService) {
        this.businessOwnerProfileService = businessOwnerProfileService;
    }

    @GetMapping
    public BusinessOwnerProfileResponse getProfile(Authentication authentication) {
        return businessOwnerProfileService.getProfile(authentication.getName());
    }

    @PutMapping
    public BusinessOwnerProfileResponse updateProfile(
            @Valid @RequestBody UpdateBusinessOwnerProfileRequest request,
            Authentication authentication) {
        return businessOwnerProfileService.updateProfile(authentication.getName(), request);
    }

    @PutMapping("/password")
    public ResponseEntity<Void> changePassword(
            @Valid @RequestBody ChangePasswordRequest request,
            Authentication authentication) {
        businessOwnerProfileService.changePassword(authentication.getName(), request);
        return ResponseEntity.noContent().build();
    }

    @ExceptionHandler(BusinessOwnerProfileNotFoundException.class)
    public ResponseEntity<ProblemDetail> handleProfileNotFound(
            BusinessOwnerProfileNotFoundException exception) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.NOT_FOUND, exception.getMessage());
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(problem);
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ProblemDetail> handleProfileAccessDenied() {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.FORBIDDEN, "Profile access denied");
        return ResponseEntity.status(HttpStatus.FORBIDDEN).body(problem);
    }

    @ExceptionHandler(EmailAlreadyExistsException.class)
    public ResponseEntity<ProblemDetail> handleEmailAlreadyExists(
            EmailAlreadyExistsException exception) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.CONFLICT, exception.getMessage());
        return ResponseEntity.status(HttpStatus.CONFLICT).body(problem);
    }

    @ExceptionHandler(IncorrectCurrentPasswordException.class)
    public ResponseEntity<ProblemDetail> handleIncorrectCurrentPassword(
            IncorrectCurrentPasswordException exception) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.BAD_REQUEST, exception.getMessage());
        return ResponseEntity.badRequest().body(problem);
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
