package com.alexstudio.ai.user.dto;

import java.time.Instant;
import com.alexstudio.ai.user.entity.UserAccount;
import com.alexstudio.ai.user.entity.UserRole;
import com.alexstudio.ai.user.entity.UserStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public final class UserDtos {
    private UserDtos() {
    }

    public record Credentials(@NotBlank String username, @NotBlank String password) {
    }
    public record Registration(@NotBlank String username,
            @NotBlank @Size(min = 6, max = 12) @Pattern(regexp = "(?s)(?=.*\\p{L})(?=.*\\p{Nd}).*") String password) {
    }
    public record CreateUser(@NotBlank String username,
            @NotBlank @Size(min = 6, max = 12) @Pattern(regexp = "(?s)(?=.*\\p{L})(?=.*\\p{Nd}).*") String password,
            @NotNull UserRole role) {
    }
    public record UpdateUser(@NotBlank String username, @NotNull UserRole role) {
    }
    public record PasswordChange(@NotBlank String currentPassword,
            @NotBlank @Size(min = 6, max = 12) @Pattern(regexp = "(?s)(?=.*\\p{L})(?=.*\\p{Nd}).*") String newPassword) {
    }
    public record PasswordReset(
            @NotBlank @Size(min = 6, max = 12) @Pattern(regexp = "(?s)(?=.*\\p{L})(?=.*\\p{Nd}).*") String password) {
    }
    public record StatusChange(@NotNull UserStatus status) {
    }
    public record LoginResponse(String accessToken, String tokenType, Instant expiresAt) {
    }
    public record UserResponse(Long id, String username, UserRole role, UserStatus status, Instant createdAt,
            Instant updatedAt) {
        public static UserResponse from(UserAccount user) {
            return new UserResponse(user.getId(), user.getUsername(), user.getRole(), user.getStatus(),
                    user.getCreatedAt(), user.getUpdatedAt());
        }
    }
}
