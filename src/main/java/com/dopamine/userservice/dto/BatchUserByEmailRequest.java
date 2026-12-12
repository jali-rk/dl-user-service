package com.dopamine.userservice.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * Request DTO for batch user data retrieval by email.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class BatchUserByEmailRequest {

    @NotNull(message = "emails must not be null")
    @Size(min = 1, max = 1000, message = "emails must contain between 1 and 1000 emails")
    private List<String> emails;
}
