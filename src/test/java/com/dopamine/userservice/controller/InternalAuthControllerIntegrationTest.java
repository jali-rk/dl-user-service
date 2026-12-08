package com.dopamine.userservice.controller;

import com.dopamine.userservice.base.BaseIntegrationTest;
import com.dopamine.userservice.domain.EmailChangeEvent;
import com.dopamine.userservice.domain.EmailChangeHistory;
import com.dopamine.userservice.domain.EmailResetToken;
import com.dopamine.userservice.domain.User;
import com.dopamine.userservice.domain.VerificationCode;
import com.dopamine.userservice.dto.CredentialsValidationRequest;
import com.dopamine.userservice.repository.EmailChangeHistoryRepository;
import com.dopamine.userservice.repository.EmailResetTokenRepository;
import com.dopamine.userservice.repository.UserRepository;
import com.dopamine.userservice.repository.VerificationCodeRepository;
import com.dopamine.userservice.util.TestDataBuilder;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import java.util.List;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Integration tests for InternalAuthController.
 * Tests authentication and password reset flows.
 */
@DisplayName("Internal Auth Controller Integration Tests")
class InternalAuthControllerIntegrationTest extends BaseIntegrationTest {

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private VerificationCodeRepository verificationCodeRepository;

    @Autowired
    private EmailResetTokenRepository emailResetTokenRepository;

    @Autowired
    private EmailChangeHistoryRepository emailChangeHistoryRepository;

    @Autowired
    private org.springframework.jdbc.core.JdbcTemplate jdbcTemplate;

    @Autowired
    private BCryptPasswordEncoder passwordEncoder;

    @Value("${user.service.internal-token}")
    private String serviceToken;

    private static final String TEST_PASSWORD = "SecurePassword123";

    @BeforeEach
    void setUp() {
        verificationCodeRepository.deleteAll();
        emailResetTokenRepository.deleteAll();
        userRepository.deleteAll();
    }

    @Test
    @DisplayName("Should validate credentials successfully for verified student")
    void shouldValidateCredentialsForVerifiedStudent() throws Exception {
        // Given
        String hashedPassword = passwordEncoder.encode(TEST_PASSWORD);
        User student = TestDataBuilder.verifiedStudent()
                .email("login@example.com")
                .passwordHash(hashedPassword)
                .build();
        userRepository.save(student);

        CredentialsValidationRequest request = CredentialsValidationRequest.builder()
                .email("login@example.com")
                .password(TEST_PASSWORD)
                .build();

        // When/Then
        mockMvc.perform(post("/internal/auth/validate-credentials")
                .header("X-Service-Token", serviceToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(asJsonString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.valid").value(true))
                .andExpect(jsonPath("$.user.email").value("login@example.com"))
                .andExpect(jsonPath("$.user.isVerified").value(true))
                .andExpect(jsonPath("$.user.lastLoginAt").exists());
    }

    @Test
    @DisplayName("Should reject login for unverified student")
    void shouldRejectUnverifiedStudent() throws Exception {
        // Given
        String hashedPassword = passwordEncoder.encode(TEST_PASSWORD);
        User student = TestDataBuilder.defaultStudent() // Not verified
                .email("unverified@example.com")
                .passwordHash(hashedPassword)
                .build();
        userRepository.save(student);

        CredentialsValidationRequest request = CredentialsValidationRequest.builder()
                .email("unverified@example.com")
                .password(TEST_PASSWORD)
                .build();

        // When/Then
        mockMvc.perform(post("/internal/auth/validate-credentials")
                .header("X-Service-Token", serviceToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(asJsonString(request)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("USER_NOT_VERIFIED"));
    }

    @Test
    @DisplayName("Should allow login for admin without verification")
    void shouldAllowAdminLoginWithoutVerification() throws Exception {
        // Given
        String hashedPassword = passwordEncoder.encode(TEST_PASSWORD);
        User admin = TestDataBuilder.defaultAdmin()
                .email("admin@example.com")
                .passwordHash(hashedPassword)
                .build();
        userRepository.save(admin);

        CredentialsValidationRequest request = CredentialsValidationRequest.builder()
                .email("admin@example.com")
                .password(TEST_PASSWORD)
                .build();

        // When/Then
        mockMvc.perform(post("/internal/auth/validate-credentials")
                .header("X-Service-Token", serviceToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(asJsonString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.valid").value(true))
                .andExpect(jsonPath("$.user.role").value("ADMIN"));
    }

    @Test
    @DisplayName("Should return 401 for wrong password")
    void shouldReturn401ForWrongPassword() throws Exception {
        // Given
        String hashedPassword = passwordEncoder.encode(TEST_PASSWORD);
        User student = TestDataBuilder.verifiedStudent()
                .email("login@example.com")
                .passwordHash(hashedPassword)
                .build();
        userRepository.save(student);

        CredentialsValidationRequest request = CredentialsValidationRequest.builder()
                .email("login@example.com")
                .password("WrongPassword")
                .build();

        // When/Then
        mockMvc.perform(post("/internal/auth/validate-credentials")
                .header("X-Service-Token", serviceToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(asJsonString(request)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_CREDENTIALS"));
    }

    @Test
    @DisplayName("Should return 401 for non-existent email")
    void shouldReturn401ForNonExistentEmail() throws Exception {
        // Given
        CredentialsValidationRequest request = CredentialsValidationRequest.builder()
                .email("nonexistent@example.com")
                .password(TEST_PASSWORD)
                .build();

        // When/Then
        mockMvc.perform(post("/internal/auth/validate-credentials")
                .header("X-Service-Token", serviceToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(asJsonString(request)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_CREDENTIALS"));
    }

    @Test
    @DisplayName("Should be case-insensitive for email login")
    void shouldBeCaseInsensitiveForEmail() throws Exception {
        // Given
        String hashedPassword = passwordEncoder.encode(TEST_PASSWORD);
        User student = TestDataBuilder.verifiedStudent()
                .email("test@example.com")
                .passwordHash(hashedPassword)
                .build();
        userRepository.save(student);

        CredentialsValidationRequest request = CredentialsValidationRequest.builder()
                .email("TEST@EXAMPLE.COM") // Different case
                .password(TEST_PASSWORD)
                .build();

        // When/Then
        mockMvc.perform(post("/internal/auth/validate-credentials")
                .header("X-Service-Token", serviceToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(asJsonString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.valid").value(true));
    }

    @Test
    @DisplayName("Should request password reset")
    void shouldRequestPasswordReset() throws Exception {
        // Given
        User user = TestDataBuilder.verifiedStudent()
                .email("reset@example.com")
                .build();
        userRepository.save(user);

        String requestJson = """
            {
                "email": "reset@example.com"
            }
            """;

        // When/Then
        mockMvc.perform(post("/internal/auth/password-reset/request")
                .header("X-Service-Token", serviceToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(requestJson))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").exists())
                .andExpect(jsonPath("$.token").exists()); // Raw token returned for BFF to send via email
    }

    @Test
    @DisplayName("Should return generic message for non-existent email in password reset")
    void shouldReturnGenericMessageForNonExistentEmailInReset() throws Exception {
        // Given
        String requestJson = """
            {
                "email": "nonexistent@example.com"
            }
            """;

        // When/Then
        mockMvc.perform(post("/internal/auth/password-reset/request")
                .header("X-Service-Token", serviceToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(requestJson))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").exists())
                .andExpect(jsonPath("$.token").doesNotExist()); // No token for non-existent user
    }

    @Test
    @DisplayName("Should validate email format in credentials request")
    void shouldValidateEmailFormat() throws Exception {
        // Given
        String invalidJson = """
            {
                "email": "invalid-email",
                "password": "password123"
            }
            """;

        // When/Then
        mockMvc.perform(post("/internal/auth/validate-credentials")
                .header("X-Service-Token", serviceToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(invalidJson))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("Should request and confirm email reset")
    void shouldRequestAndConfirmEmailReset() throws Exception {
        // Given
        User user = TestDataBuilder.verifiedStudent()
                .email("old@example.com")
                .build();
        user = userRepository.save(user);

        String requestJson = String.format("""
            {
              \"userId\": \"%s\",
              \"oldEmail\": \"old@example.com\",
              \"newEmail\": \"new@example.com\"
            }
            """, user.getId());

        // When: request token
        String responseBody = mockMvc.perform(post("/internal/auth/email-reset/request")
                .header("X-Service-Token", serviceToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(requestJson))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").exists())
                .andReturn()
                .getResponse()
                .getContentAsString();

        // Extract token from JSON without adding new deps (simple parse)
        String token = responseBody.replaceAll(".*\\\"token\\\"\\s*:\\s*\\\"([^\\\"]+)\\\".*", "$1");
        assertThat(token).isNotBlank();

        // Confirm
        String confirmJson = String.format("""
            {
              \"token\": \"%s\"
            }
            """, token);

        mockMvc.perform(post("/internal/auth/email-reset/confirm")
                .header("X-Service-Token", serviceToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(confirmJson))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.newEmail").value("new@example.com"));

        // Then: user email actually updated
        User updated = userRepository.findById(user.getId()).orElseThrow();
        assertThat(updated.getEmail()).isEqualTo("new@example.com");
    }

    @Test
    @DisplayName("Should replace a pending email-change link, limit request rate and trace every attempt")
    void shouldReplacePendingLinkAndTraceAttempts() throws Exception {
        User user = userRepository.save(TestDataBuilder.verifiedStudent().id(null).email("old@example.com").build());

        assertThat(requestEmailChange(user, "first@example.com").getStatus()).isEqualTo(200);

        // Immediate retry is refused (cooldown)
        assertThat(requestEmailChange(user, "first@example.com").getStatus()).isEqualTo(429);

        // Pretend the first request was 2 minutes ago, then ask again (typed with capitals)
        emailChangeHistoryRepository.flush();
        jdbcTemplate.update("UPDATE email_change_history SET created_at = created_at - INTERVAL '2 minutes' WHERE user_id = ?",
                user.getId());
        var second = requestEmailChange(user, "Second@Example.COM");
        assertThat(second.getStatus()).isEqualTo(200);
        String token = second.getContentAsString().replaceAll(".*\"token\"\\s*:\\s*\"([^\"]+)\".*", "$1");

        // The test transaction never commits, so flush to hit the
        // one-pending-link-per-user unique index the way a real commit does.
        emailResetTokenRepository.flush();

        // Only the latest link is left, still unclicked
        List<EmailResetToken> tokens = emailResetTokenRepository.findAll();
        assertThat(tokens).singleElement().satisfies(t -> {
            assertThat(t.getNewEmail()).isEqualTo("second@example.com");
            assertThat(t.isUsed()).isFalse();
        });

        mockMvc.perform(post("/internal/auth/email-reset/confirm")
                .header("X-Service-Token", serviceToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(String.format("{\"token\": \"%s\"}", token)))
                .andExpect(status().isOk());

        List<EmailChangeHistory> history = emailChangeHistoryRepository.findByUserIdOrderBySeqAsc(user.getId());
        assertThat(history).extracting(EmailChangeHistory::getEvent, EmailChangeHistory::getNewEmail)
                .containsExactly(
                        tuple(EmailChangeEvent.REQUESTED, "first@example.com"),
                        tuple(EmailChangeEvent.REQUESTED, "second@example.com"),
                        tuple(EmailChangeEvent.CONFIRMED, "second@example.com"));
    }

    private org.springframework.mock.web.MockHttpServletResponse requestEmailChange(User user, String newEmail) throws Exception {
        return mockMvc.perform(post("/internal/auth/email-reset/request")
                        .header("X-Service-Token", serviceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(String.format("""
                            {"userId": "%s", "oldEmail": "old@example.com", "newEmail": "%s"}
                            """, user.getId(), newEmail)))
                .andReturn().getResponse();
    }

    @Test
    @DisplayName("Should return 409 when requesting email reset to an already-used email")
    void shouldReturn409WhenNewEmailAlreadyUsed() throws Exception {
        User user1 = userRepository.save(TestDataBuilder.verifiedStudent().email("a@example.com").build());
        userRepository.save(TestDataBuilder.verifiedStudent().email("taken@example.com").build());

        String requestJson = String.format("""
            {
              \"userId\": \"%s\",
              \"oldEmail\": \"a@example.com\",
              \"newEmail\": \"taken@example.com\"
            }
            """, user1.getId());

        mockMvc.perform(post("/internal/auth/email-reset/request")
                .header("X-Service-Token", serviceToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(requestJson))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("EMAIL_ALREADY_IN_USE"));
    }
}
