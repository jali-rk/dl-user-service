package com.dopamine.userservice.controller;

import com.dopamine.userservice.dto.BatchUserByEmailRequest;
import com.dopamine.userservice.dto.BatchUserRequest;
import com.dopamine.userservice.dto.UserPublicBatchView;
import com.dopamine.userservice.dto.UserPublicView;
import com.dopamine.userservice.service.UserService;
import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

/**
 * Controller for generic user operations.
 * Provides endpoints for user lookup by ID or email.
 */
@RestController
@RequestMapping("/users")
@Slf4j
public class UserController {

    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    /**
     * Get user by ID (any role).
     * GET /users/{userId}
     */
    @GetMapping("/{userId}")
    public ResponseEntity<UserPublicView> getUserById(@PathVariable UUID userId) {
        log.debug("Get user request for ID: {}", userId);
        UserPublicView user = userService.getUserById(userId);
        return ResponseEntity.ok(user);
    }

    /**
     * Get user by email.
     * GET /users/by-email?email={email}
     */
    @GetMapping("/by-email")
    public ResponseEntity<UserPublicView> getUserByEmail(@RequestParam String email) {
        log.debug("Get user request for email: {}", email);
        UserPublicView user = userService.getUserByEmail(email);
        return ResponseEntity.ok(user);
    }

    /**
     * Get public data for multiple users in batch.
     * POST /users/batch/public
     *
     * Returns minimal user information (id, fullName, whatsappNumber, email, codeNumber).
     * Only returns users with status = ACTIVE and isVerified = true.
     * Maximum 1000 user IDs per request.
     *
     * Users not found, not ACTIVE, or not verified are excluded from the response.
     */
    @PostMapping("/batch/public")
    public ResponseEntity<List<UserPublicBatchView>> getBatchUserPublicData(
            @Valid @RequestBody BatchUserRequest request) {
        log.info("Batch user data request for {} user IDs", request.getUserIds().size());
        List<UserPublicBatchView> users = userService.findUsersByIdsPublicData(request.getUserIds());
        log.debug("Returning {} ACTIVE and verified users from batch request", users.size());
        return ResponseEntity.ok(users);
    }

    /**
     * Get public data for multiple users by email in batch (case-insensitive).
     * POST /users/batch/public/by-email
     *
     * Same fields and filtering as POST /users/batch/public. Maximum 1000 emails per request.
     * Used by BFF to resolve legacy quiz attempts whose studentId is an email.
     */
    @PostMapping("/batch/public/by-email")
    public ResponseEntity<List<UserPublicBatchView>> getBatchUserPublicDataByEmail(
            @Valid @RequestBody BatchUserByEmailRequest request) {
        log.info("Batch user data request for {} emails", request.getEmails().size());
        List<UserPublicBatchView> users = userService.findUsersByEmailsPublicData(request.getEmails());
        return ResponseEntity.ok(users);
    }
}

