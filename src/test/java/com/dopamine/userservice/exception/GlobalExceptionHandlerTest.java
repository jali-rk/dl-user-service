package com.dopamine.userservice.exception;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import static org.hamcrest.Matchers.containsStringIgnoringCase;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Checks the HTTP mapping of the NIC-related exception handlers through a real MVC dispatch.
 * Uses a standalone MockMvc with a throwaway controller, so no database or security config is needed.
 */
@DisplayName("GlobalExceptionHandler NIC and integrity mapping")
class GlobalExceptionHandlerTest {

    private MockMvc mockMvc;

    @RestController
    static class ThrowingController {

        @GetMapping("/nic-in-use")
        void nicInUse() {
            throw new NicAlreadyInUseException("An account with this NIC already exists");
        }

        @GetMapping("/nic-constraint")
        void nicConstraint() {
            throw integrityViolation("duplicate key value violates unique constraint \"ux_users_nic\"");
        }

        @GetMapping("/email-constraint")
        void emailConstraint() {
            throw integrityViolation("duplicate key value violates unique constraint \"idx_users_email_unique\"");
        }

        @GetMapping("/not-null")
        void notNull() {
            throw integrityViolation("null value in column \"full_name\" violates not-null constraint");
        }

        private static DataIntegrityViolationException integrityViolation(String dbMessage) {
            return new DataIntegrityViolationException("could not execute statement", new RuntimeException(dbMessage));
        }
    }

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(new ThrowingController())
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    @DisplayName("NicAlreadyInUseException returns a generic 400 that doesn't reveal the NIC is registered")
    void nicAlreadyInUseReturnsGenericError() throws Exception {
        mockMvc.perform(get("/nic-in-use"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_USER_DETAILS"))
                .andExpect(jsonPath("$.message").value(GlobalExceptionHandler.INVALID_USER_DETAILS_MESSAGE))
                .andExpect(jsonPath("$.message").value(not(containsStringIgnoringCase("NIC"))));
    }

    @Test
    @DisplayName("ux_users_nic violation returns the same generic 400")
    void nicConstraintViolationReturnsGenericError() throws Exception {
        mockMvc.perform(get("/nic-constraint"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_USER_DETAILS"))
                .andExpect(jsonPath("$.message").value(GlobalExceptionHandler.INVALID_USER_DETAILS_MESSAGE));
    }

    @Test
    @DisplayName("idx_users_email_unique violation returns 409 EMAIL_ALREADY_IN_USE")
    void emailConstraintViolationMapsTo409() throws Exception {
        mockMvc.perform(get("/email-constraint"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("EMAIL_ALREADY_IN_USE"));
    }

    @Test
    @DisplayName("Other integrity violations return 500, not a conflict")
    void otherIntegrityViolationMapsTo500() throws Exception {
        mockMvc.perform(get("/not-null"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.code").value("INTERNAL_SERVER_ERROR"));
    }
}
