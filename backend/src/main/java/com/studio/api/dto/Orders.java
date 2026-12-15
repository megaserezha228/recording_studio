package com.studio.api.dto;

import jakarta.validation.constraints.*;
import java.time.*;
import java.util.*;
import static com.studio.api.domain.StudioTypes.*;
import com.studio.api.domain.RecordingOrder;

public final class Orders {
    private Orders() {
    }

    public record Input(@NotBlank @Pattern(regexp = "[A-Za-z0-9_-]{1,60}") String code,
            @NotBlank @Size(min = 3, max = 200) String title, @NotBlank @Size(max = 4000) String description,
            @NotNull Status status, @NotNull Type type, @NotNull Priority priority, @Positive int clientId,
            @NotNull LocalDate recordingDate, @Min(1) @Max(12) int hours, boolean paid,
            @NotNull @Size(max = 30) Set<@NotBlank @Size(max = 40) String> tags, Long version) {
    }

    public record View(UUID id, String code, String title, String description, Status status, Type type,
            Priority priority, int clientId, LocalDate recordingDate, int hours, int price, boolean paid,
            Set<String> tags, Load workload, boolean archived, long version, LocalDateTime createdAt,
            LocalDateTime updatedAt) {
        public static View of(RecordingOrder o) {
            return new View(o.uuid, o.code, o.title, o.description, o.status, o.type, o.priority, o.clientId,
                    o.recordingDate, o.hours, o.price, o.paid, Set.copyOf(o.tags), o.workload(), o.archived,
                    o.version, o.createdAt, o.updatedAt);
        }
    }

    public record Bulk(@NotEmpty @Size(max = 200) Set<@NotNull UUID> ids, @NotNull Operation operation,
            Status status, @Size(max = 40) String tag) {
    }
    public record Failure(UUID id, String message) {
    }
    public record BulkResult(List<UUID> success, List<Failure> errors) {
    }
    public record Note(@NotBlank @Size(max = 2000) String body, boolean pinned) {
    }
    public record Client(@NotBlank @Size(max = 100) String fullName,
            @Email @NotBlank @Size(max = 100) String email,
            @Pattern(regexp = "[+0-9() -]{5,20}") @NotNull String phone, @NotNull ClientRole role,
            boolean active) {
    }
}
