package com.ant.dealshield.controller;

import com.ant.dealshield.dto.LoginRequest;
import com.ant.dealshield.dto.LoginResponse;
import com.ant.dealshield.dto.RegistrationRequest;
import com.ant.dealshield.dto.RegistrationResponse;
import com.ant.dealshield.exception.EmailAlreadyExistsException;
import com.ant.dealshield.exception.InvalidCredentialsException;
import com.ant.dealshield.service.AuthenticationResult;
import com.ant.dealshield.service.AuthenticationService;
import com.ant.dealshield.service.JwtTokenService;
import com.ant.dealshield.service.RegistrationService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private static final String REGISTRATION_ACKNOWLEDGEMENT =
            "Request processed. You can try signing in; if you already have an account, use your existing credentials.";

    private final RegistrationService registrationService;
    private final AuthenticationService authenticationService;
    private final JwtTokenService jwtTokenService;

    public AuthController(
            RegistrationService registrationService,
            AuthenticationService authenticationService,
            JwtTokenService jwtTokenService) {
        this.registrationService = registrationService;
        this.authenticationService = authenticationService;
        this.jwtTokenService = jwtTokenService;
    }

    @PostMapping("/register")
    public ResponseEntity<RegistrationResponse> register(
            @Valid @RequestBody RegistrationRequest request) {
        registrationService.register(request);
        return ResponseEntity.ok(new RegistrationResponse(REGISTRATION_ACKNOWLEDGEMENT));
    }

    @PostMapping("/login")
    public ResponseEntity<LoginResponse> login(@Valid @RequestBody LoginRequest request) {
        AuthenticationResult authenticationResult = authenticationService.authenticate(request);
        String accessToken = jwtTokenService.generateToken(authenticationResult);

        LoginResponse response = new LoginResponse(
                accessToken,
                "Bearer",
                authenticationResult.userId(),
                authenticationResult.email(),
                authenticationResult.role());
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(response);
    }

    @ExceptionHandler(EmailAlreadyExistsException.class)
    public ResponseEntity<RegistrationResponse> handleEmailAlreadyExists() {
        return ResponseEntity.ok(new RegistrationResponse(REGISTRATION_ACKNOWLEDGEMENT));
    }

    @ExceptionHandler(InvalidCredentialsException.class)
    public ResponseEntity<ProblemDetail> handleInvalidCredentials(
            InvalidCredentialsException exception) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.UNAUTHORIZED, "Invalid email or password");
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(problem);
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
