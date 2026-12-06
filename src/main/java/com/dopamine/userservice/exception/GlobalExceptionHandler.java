package com.dopamine.userservice.exception;

import com.dopamine.userservice.dto.ErrorObject;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.HashMap;
import java.util.Map;

/**
 * Global exception handler for all controllers.
 */
@RestControllerAdvice
@Slf4j
public class GlobalExceptionHandler {

    @ExceptionHandler(UserAlreadyExistsException.class)
    public ResponseEntity<ErrorObject> handleUserAlreadyExists(UserAlreadyExistsException ex) {
        log.warn("User already exists: {}", ex.getMessage());
        ErrorObject error = ErrorObject.builder()
                .code("USER_ALREADY_EXISTS")
                .message(ex.getMessage())
                .build();
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(error);
    }

    @ExceptionHandler(UserNotFoundException.class)
    public ResponseEntity<ErrorObject> handleUserNotFound(UserNotFoundException ex) {
        log.warn("User not found: {}", ex.getMessage());
        ErrorObject error = ErrorObject.builder()
                .code("USER_NOT_FOUND")
                .message(ex.getMessage())
                .build();
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(error);
    }

    @ExceptionHandler(InvalidVerificationCodeException.class)
    public ResponseEntity<ErrorObject> handleInvalidVerificationCode(InvalidVerificationCodeException ex) {
        log.warn("Invalid verification code: {}", ex.getMessage());
        ErrorObject error = ErrorObject.builder()
                .code("INVALID_VERIFICATION_CODE")
                .message(ex.getMessage())
                .build();
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(error);
    }

    @ExceptionHandler(InvalidCredentialsException.class)
    public ResponseEntity<ErrorObject> handleInvalidCredentials(InvalidCredentialsException ex) {
        log.warn("Invalid credentials: {}", ex.getMessage());
        ErrorObject error = ErrorObject.builder()
                .code("INVALID_CREDENTIALS")
                .message(ex.getMessage())
                .build();
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(error);
    }

    @ExceptionHandler(UnverifiedUserException.class)
    public ResponseEntity<ErrorObject> handleUnverifiedUser(UnverifiedUserException ex) {
        log.warn("Unverified user: {}", ex.getMessage());
        ErrorObject error = ErrorObject.builder()
                .code("USER_NOT_VERIFIED")
                .message(ex.getMessage())
                .build();
        return ResponseEntity.status(HttpStatus.FORBIDDEN).body(error);
    }

    @ExceptionHandler(InvalidPasswordResetTokenException.class)
    public ResponseEntity<ErrorObject> handleInvalidPasswordResetToken(InvalidPasswordResetTokenException ex) {
        log.warn("Invalid password reset token: {}", ex.getMessage());
        ErrorObject error = ErrorObject.builder()
                .code("INVALID_PASSWORD_RESET_TOKEN")
                .message(ex.getMessage())
                .build();
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(error);
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<ErrorObject> handleIllegalArgument(IllegalArgumentException ex) {
        log.warn("Illegal argument: {}", ex.getMessage());
        ErrorObject error = ErrorObject.builder()
                .code("INVALID_ARGUMENT")
                .message(ex.getMessage())
                .build();
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(error);
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorObject> handleValidationErrors(MethodArgumentNotValidException ex) {
        Map<String, String> errors = new HashMap<>();
        ex.getBindingResult().getAllErrors().forEach((error) -> {
            String fieldName = ((FieldError) error).getField();
            String errorMessage = error.getDefaultMessage();
            errors.put(fieldName, errorMessage);
        });

        log.warn("Validation errors: {}", errors);

        // Special handling for batch endpoint size validation
        if (errors.containsKey("userIds") &&
            (errors.get("userIds").contains("1000") || errors.get("userIds").contains("between"))) {
            ErrorObject error = ErrorObject.builder()
                    .code("BATCH_SIZE_EXCEEDED")
                    .message("Maximum 1000 user IDs allowed per request")
                    .build();
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(error);
        }

        ErrorObject error = ErrorObject.builder()
                .code("VALIDATION_ERROR")
                .message("Validation failed")
                .details(errors)
                .build();
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(error);
    }

    @ExceptionHandler(InvalidEmailResetTokenException.class)
    public ResponseEntity<ErrorObject> handleInvalidEmailResetToken(InvalidEmailResetTokenException ex) {
        log.warn("Invalid email reset token: {}", ex.getMessage());
        ErrorObject error = ErrorObject.builder()
                .code("INVALID_EMAIL_RESET_TOKEN")
                .message(ex.getMessage())
                .build();
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(error);
    }

    @ExceptionHandler(EmailAlreadyInUseException.class)
    public ResponseEntity<ErrorObject> handleEmailAlreadyInUse(EmailAlreadyInUseException ex) {
        log.warn("Email already in use: {}", ex.getMessage());
        ErrorObject error = ErrorObject.builder()
                .code("EMAIL_ALREADY_IN_USE")
                .message(ex.getMessage())
                .build();
        return ResponseEntity.status(HttpStatus.CONFLICT).body(error);
    }

    /**
     * Response sent to the client when a NIC is already registered.
     * Deliberately generic: saying "this NIC is already registered" (or answering 409) would let
     * anyone check whether a given NIC has an account. The specific reason is only in the server log.
     */
    static final String INVALID_USER_DETAILS_CODE = "INVALID_USER_DETAILS";
    static final String INVALID_USER_DETAILS_MESSAGE =
            "We couldn't process your details. Please check the information you entered and try again.";

    @ExceptionHandler(NicAlreadyInUseException.class)
    public ResponseEntity<ErrorObject> handleNicAlreadyInUse(NicAlreadyInUseException ex) {
        log.warn("NIC already in use: {}", ex.getMessage());
        ErrorObject error = ErrorObject.builder()
                .code(INVALID_USER_DETAILS_CODE)
                .message(INVALID_USER_DETAILS_MESSAGE)
                .build();
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(error);
    }

    /**
     * Safety net for known unique-constraint violations that slip past the service-level checks
     * (e.g. two concurrent registrations with the same NIC). The NIC constraint gets the same
     * generic 400 as the service-level check; the email constraint maps to 409. Any other
     * integrity violation (NOT NULL, foreign key, unknown constraint) is a bug or bad request and
     * goes to the generic 500 so it isn't hidden as a "conflict".
     *
     * Constraint names come from the Flyway migrations: ux_users_nic (V7) and
     * idx_users_email_unique (V1). The database message is not logged because it contains the
     * conflicting value (the NIC or email).
     */
    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ErrorObject> handleDataIntegrityViolation(DataIntegrityViolationException ex) {
        String detail = ex.getMostSpecificCause().getMessage();
        if (detail != null && detail.contains("ux_users_nic")) {
            log.warn("NIC unique constraint (ux_users_nic) violated");
            return handleNicAlreadyInUse(new NicAlreadyInUseException("An account with this NIC already exists"));
        }
        if (detail != null && detail.contains("idx_users_email_unique")) {
            log.warn("Email unique constraint (idx_users_email_unique) violated");
            return handleEmailAlreadyInUse(new EmailAlreadyInUseException("An account with this email already exists"));
        }
        return handleGenericException(ex);
    }

    @ExceptionHandler(PaperCenterAlreadyExistsException.class)
    public ResponseEntity<ErrorObject> handlePaperCenterAlreadyExists(PaperCenterAlreadyExistsException ex) {
        log.warn("Paper center already exists: {}", ex.getMessage());
        ErrorObject error = ErrorObject.builder()
                .code("PAPER_CENTER_ALREADY_EXISTS")
                .message(ex.getMessage())
                .build();
        return ResponseEntity.status(HttpStatus.CONFLICT).body(error);
    }

    @ExceptionHandler(PaperCenterNotFoundException.class)
    public ResponseEntity<ErrorObject> handlePaperCenterNotFound(PaperCenterNotFoundException ex) {
        log.warn("Paper center not found: {}", ex.getMessage());
        ErrorObject error = ErrorObject.builder()
                .code("PAPER_CENTER_NOT_FOUND")
                .message(ex.getMessage())
                .build();
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(error);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorObject> handleGenericException(Exception ex) {
        log.error("Unexpected error occurred", ex);
        ErrorObject error = ErrorObject.builder()
                .code("INTERNAL_SERVER_ERROR")
                .message("An unexpected error occurred. Please try again later.")
                .build();
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(error);
    }
}
