package com.studio.api.dto;

import com.studio.api.security.Role;
import jakarta.validation.constraints.*;
import java.util.Set;
import java.util.UUID;

public final class AuthData {
    private AuthData() {}

    public record Login(@NotBlank @Email @Size(max=100) String email, @NotBlank @Size(max=72) String password) {}
    public record Refresh(@NotBlank @Pattern(regexp="[A-Za-z0-9_-]{43}") String refreshToken) {}
    public record PasswordChange(@NotBlank @Size(max=72) String currentPassword,
                                 @NotBlank @Size(max=72) String newPassword) {}
    public record PasswordReset(@NotBlank @Size(max=72) String temporaryPassword) {}
    public record User(UUID id, String email, String name, boolean active, boolean mustChangePassword, Set<Role> roles) {}
    public record Tokens(String accessToken, String refreshToken, long expiresIn, User user) {}
    public record UserInput(@NotBlank @Email @Size(max=100) String email, @NotBlank @Size(max=100) String name,
                            @NotEmpty Set<@NotNull Role> roles, @NotNull Boolean active) {}
    public record UserCreate(@NotNull @jakarta.validation.Valid UserInput user,
                             @NotBlank @Size(max=72) String temporaryPassword) {}
}
