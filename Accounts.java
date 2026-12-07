package com.studio.api.dto;

import java.util.UUID;
import jakarta.validation.constraints.*;
import com.studio.api.domain.StudioTypes.Role;

public final class Accounts {
    private Accounts() {
    }
    public enum ClientType { WEB, NATIVE }
    public record Login(@NotBlank @Email @Size(max = 150) String email,
            @NotBlank @Size(max = 72) String password, ClientType clientType) {
    }
    public record Token(@NotBlank @Size(max = 200) String refreshToken, ClientType clientType) {
    }
    public record Password(@NotBlank String currentPassword, @NotBlank String newPassword) {
    }
    public record Profile(UUID id, String name, String email, Role role, boolean active, boolean temporary,
            long generation) {
    }
    public record Session(String accessToken, String refreshToken, Profile user) {
    }
    public record Edit(@NotBlank @Size(max = 100) String name, @Email @NotBlank @Size(max = 150) String email,
            @NotNull Role role, boolean active, String temporaryPassword) {
    }
    public record Reset(@NotBlank String temporaryPassword) {
    }
}
