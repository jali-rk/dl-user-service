package com.dopamine.userservice.exception;

import com.dopamine.userservice.dto.ErrorObject;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;

import java.sql.SQLException;

import static org.assertj.core.api.Assertions.assertThat;

class GlobalExceptionHandlerTest {

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();
    private final MockHttpServletRequest request =
            new MockHttpServletRequest("POST", "/userservice/students/registrations");

    private static DataIntegrityViolationException integrityError(String sqlState) {
        return new DataIntegrityViolationException("could not execute statement",
                new SQLException("ERROR: violation", sqlState));
    }

    @Test
    void uniqueViolationReturns409() {
        ResponseEntity<ErrorObject> response = handler.handleDataIntegrityViolation(integrityError("23505"), request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(response.getBody().getCode()).isEqualTo("DATA_CONFLICT");
    }

    @Test
    void otherIntegrityViolationsReturn500() {
        // not_null_violation, foreign_key_violation, string_data_right_truncation
        for (String sqlState : new String[] {"23502", "23503", "22001"}) {
            ResponseEntity<ErrorObject> response = handler.handleDataIntegrityViolation(integrityError(sqlState), request);

            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
            assertThat(response.getBody().getCode()).isEqualTo("INTERNAL_SERVER_ERROR");
        }
    }

    @Test
    void redactedChainMasksEmailsAndKeepsStackTraces() {
        Exception cause = new UserNotFoundException("User not found with email: jane.doe@example.com");
        RuntimeException wrapped = new RuntimeException("wrapper for jane.doe@example.com", cause);

        Throwable copy = GlobalExceptionHandler.redacted(wrapped, 0);

        assertThat(copy.getMessage()).doesNotContain("jane.doe@example.com").contains("[email]");
        assertThat(copy.getCause().getMessage()).doesNotContain("jane.doe@example.com")
                .contains(UserNotFoundException.class.getName());
        assertThat(copy.getStackTrace()).isEqualTo(wrapped.getStackTrace());
    }
}
