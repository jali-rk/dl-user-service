package com.dopamine.userservice.exception;

import com.dopamine.userservice.dto.ErrorObject;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.sql.SQLException;
import java.util.HashMap;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Global exception handler for all controllers.
 *
 * Log lines carry an error code and the request path (method + URI). Path
 * variables on this service are IDs only, so the path identifies the user on
 * per-user endpoints without logging personal data. Exception messages are
 * not logged where they can contain an email or row values.
 */
@RestControllerAdvice
@Slf4j
public class GlobalExceptionHandler {

    /** PostgreSQL SQLSTATE for unique_violation. */
    private static final String UNIQUE_VIOLATION = "23505";

    private static final Pattern EMAIL = Pattern.compile("[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}");

    @ExceptionHandler(UserAlreadyExistsException.class)
    public ResponseEntity<ErrorObject> handleUserAlreadyExists(UserAlreadyExistsException ex, HttpServletRequest request) {
        log.warn("USER_ALREADY_EXISTS path={}", path(request));
        return error(HttpStatus.BAD_REQUEST, "USER_ALREADY_EXISTS", ex.getMessage());
    }

    @ExceptionHandler(UserNotFoundException.class)
    public ResponseEntity<ErrorObject> handleUserNotFound(UserNotFoundException ex, HttpServletRequest request) {
        log.warn("USER_NOT_FOUND path={}", path(request));
        return error(HttpStatus.NOT_FOUND, "USER_NOT_FOUND", ex.getMessage());
    }

    @ExceptionHandler(InvalidVerificationCodeException.class)
    public ResponseEntity<ErrorObject> handleInvalidVerificationCode(InvalidVerificationCodeException ex, HttpServletRequest request) {
        log.warn("INVALID_VERIFICATION_CODE path={} reason={}", path(request), mask(ex.getMessage()));
        return error(HttpStatus.BAD_REQUEST, "INVALID_VERIFICATION_CODE", ex.getMessage());
    }

    @ExceptionHandler(InvalidCredentialsException.class)
    public ResponseEntity<ErrorObject> handleInvalidCredentials(InvalidCredentialsException ex, HttpServletRequest request) {
        log.warn("INVALID_CREDENTIALS path={}", path(request));
        return error(HttpStatus.UNAUTHORIZED, "INVALID_CREDENTIALS", ex.getMessage());
    }

    @ExceptionHandler(UnverifiedUserException.class)
    public ResponseEntity<ErrorObject> handleUnverifiedUser(UnverifiedUserException ex, HttpServletRequest request) {
        log.warn("USER_NOT_VERIFIED path={}", path(request));
        return error(HttpStatus.FORBIDDEN, "USER_NOT_VERIFIED", ex.getMessage());
    }

    @ExceptionHandler(InvalidPasswordResetTokenException.class)
    public ResponseEntity<ErrorObject> handleInvalidPasswordResetToken(InvalidPasswordResetTokenException ex, HttpServletRequest request) {
        log.warn("INVALID_PASSWORD_RESET_TOKEN path={} reason={}", path(request), mask(ex.getMessage()));
        return error(HttpStatus.BAD_REQUEST, "INVALID_PASSWORD_RESET_TOKEN", ex.getMessage());
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<ErrorObject> handleIllegalArgument(IllegalArgumentException ex, HttpServletRequest request) {
        log.warn("INVALID_ARGUMENT path={} reason={}", path(request), mask(ex.getMessage()));
        return error(HttpStatus.BAD_REQUEST, "INVALID_ARGUMENT", ex.getMessage());
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorObject> handleValidationErrors(MethodArgumentNotValidException ex, HttpServletRequest request) {
        Map<String, String> errors = new HashMap<>();
        ex.getBindingResult().getAllErrors().forEach((error) -> {
            String fieldName = ((FieldError) error).getField();
            String errorMessage = error.getDefaultMessage();
            errors.put(fieldName, errorMessage);
        });

        // Field names and constraint messages only; rejected values are not logged.
        log.warn("VALIDATION_ERROR path={} errors={}", path(request), errors);

        // Special handling for batch endpoint size validation
        if (errors.containsKey("userIds") &&
            (errors.get("userIds").contains("1000") || errors.get("userIds").contains("between"))) {
            return error(HttpStatus.BAD_REQUEST, "BATCH_SIZE_EXCEEDED", "Maximum 1000 user IDs allowed per request");
        }

        ErrorObject error = ErrorObject.builder()
                .code("VALIDATION_ERROR")
                .message("Validation failed")
                .details(errors)
                .build();
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(error);
    }

    @ExceptionHandler(InvalidEmailResetTokenException.class)
    public ResponseEntity<ErrorObject> handleInvalidEmailResetToken(InvalidEmailResetTokenException ex, HttpServletRequest request) {
        log.warn("INVALID_EMAIL_RESET_TOKEN path={} reason={}", path(request), mask(ex.getMessage()));
        return error(HttpStatus.BAD_REQUEST, "INVALID_EMAIL_RESET_TOKEN", ex.getMessage());
    }

    @ExceptionHandler(EmailAlreadyInUseException.class)
    public ResponseEntity<ErrorObject> handleEmailAlreadyInUse(EmailAlreadyInUseException ex, HttpServletRequest request) {
        log.warn("EMAIL_ALREADY_IN_USE path={}", path(request));
        return error(HttpStatus.CONFLICT, "EMAIL_ALREADY_IN_USE", ex.getMessage());
    }

    @ExceptionHandler(PaperCenterAlreadyExistsException.class)
    public ResponseEntity<ErrorObject> handlePaperCenterAlreadyExists(PaperCenterAlreadyExistsException ex, HttpServletRequest request) {
        log.warn("PAPER_CENTER_ALREADY_EXISTS path={} reason={}", path(request), mask(ex.getMessage()));
        return error(HttpStatus.CONFLICT, "PAPER_CENTER_ALREADY_EXISTS", ex.getMessage());
    }

    @ExceptionHandler(PaperCenterNotFoundException.class)
    public ResponseEntity<ErrorObject> handlePaperCenterNotFound(PaperCenterNotFoundException ex, HttpServletRequest request) {
        log.warn("PAPER_CENTER_NOT_FOUND path={} reason={}", path(request), mask(ex.getMessage()));
        return error(HttpStatus.NOT_FOUND, "PAPER_CENTER_NOT_FOUND", ex.getMessage());
    }

    /**
     * Database integrity failures. Only a unique violation (SQLSTATE 23505,
     * e.g. duplicate NIC) is a conflict and returns 409. NOT NULL, foreign-key,
     * check and value-too-long failures mean a missing validation or a bug, so
     * they stay 500 as before.
     *
     * The exception message can contain the failed row, so it is never logged
     * or returned: only the SQLSTATE, the constraint name and the request path.
     */
    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ErrorObject> handleDataIntegrityViolation(
            DataIntegrityViolationException ex, HttpServletRequest request) {
        String constraint = null;
        String sqlState = null;
        for (Throwable t = ex; t != null; t = t.getCause()) {
            if (constraint == null && t instanceof ConstraintViolationException cve) {
                constraint = cve.getConstraintName();
            }
            if (sqlState == null && t instanceof SQLException sqle) {
                sqlState = sqle.getSQLState();
            }
        }

        if (UNIQUE_VIOLATION.equals(sqlState)) {
            log.warn("DATA_CONFLICT sqlState={} constraint={} path={}", sqlState, constraint, path(request));
            return error(HttpStatus.CONFLICT, "DATA_CONFLICT", "The request conflicts with existing data.");
        }

        log.error("DATA_INTEGRITY_VIOLATION sqlState={} constraint={} path={}", sqlState, constraint, path(request));
        return error(HttpStatus.INTERNAL_SERVER_ERROR, "INTERNAL_SERVER_ERROR",
                "An unexpected error occurred. Please try again later.");
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorObject> handleGenericException(Exception ex, HttpServletRequest request) {
        // Log a copy of the exception chain with emails masked, keeping the stack traces.
        log.error("INTERNAL_SERVER_ERROR path={}", path(request), redacted(ex, 0));
        return error(HttpStatus.INTERNAL_SERVER_ERROR, "INTERNAL_SERVER_ERROR",
                "An unexpected error occurred. Please try again later.");
    }

    private static ResponseEntity<ErrorObject> error(HttpStatus status, String code, String message) {
        return ResponseEntity.status(status).body(ErrorObject.builder().code(code).message(message).build());
    }

    private static String path(HttpServletRequest request) {
        return request.getMethod() + " " + request.getRequestURI();
    }

    static String mask(String message) {
        return message == null ? null : EMAIL.matcher(message).replaceAll("[email]");
    }

    /** Copies a throwable chain with masked messages and the original stack traces. */
    static Throwable redacted(Throwable t, int depth) {
        if (t == null || depth > 20) {
            return null;
        }
        RedactedException copy = new RedactedException(
                t.getClass().getName() + ": " + mask(t.getMessage()), redacted(t.getCause(), depth + 1));
        copy.setStackTrace(t.getStackTrace());
        return copy;
    }

    static final class RedactedException extends RuntimeException {
        RedactedException(String message, Throwable cause) {
            super(message, cause, false, true);
        }
    }
}
