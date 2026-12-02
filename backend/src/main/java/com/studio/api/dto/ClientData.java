package com.studio.api.dto;

import com.studio.api.domain.*;
import jakarta.validation.constraints.*;
import java.util.UUID;

public final class ClientData {
    private ClientData() {}

    public record Input(@NotBlank @Size(max=100) String name, @NotBlank @Email @Size(max=100) String email,
                        @NotBlank @Pattern(regexp="[+0-9() .-]{5,20}") String phone,
                        @NotNull ClientRole role, @NotNull Boolean active) {}
    public record Details(UUID id, String name, String email, String phone, ClientRole role, boolean active) {
        public static Details from(Client value) {
            return new Details(value.uuid(), value.fullName(), value.email(), value.phone(), value.role(), value.active());
        }
    }
}
