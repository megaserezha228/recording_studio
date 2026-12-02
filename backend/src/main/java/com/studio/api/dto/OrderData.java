package com.studio.api.dto;

import com.studio.api.domain.*;
import jakarta.validation.constraints.*;
import java.time.*;
import java.util.*;

public final class OrderData {
    private OrderData() {}

    public enum Comparison { EQ, LT, LTE, GT, GTE }
    public enum Archive { ACTIVE, ARCHIVED, ALL }
    public enum BulkAction { ARCHIVE, RESTORE, STATUS, ADD_TAG, REMOVE_TAG }
    public enum ImportMode { CREATE_ONLY, UPSERT }
    public enum PriceBand { LOW, MEDIUM, HIGH }

    public record Input(@NotBlank @Pattern(regexp="[A-Z0-9][A-Z0-9_-]{0,39}") String code,
                        @NotBlank @Size(max=200) String title, @NotBlank @Size(max=4000) String description,
                        @NotNull UUID clientId, @NotNull OrderStatus status, @NotNull RecordingType type,
                        @NotNull Priority priority, @NotNull LocalDate recordingDate,
                        @NotNull @Min(1) @Max(12) Integer hours, @NotNull Boolean depositPaid,
                        @NotNull @Size(max=20) Set<@NotBlank @Size(max=32) String> tags,
                        @PositiveOrZero Long version) {}

    public record Details(UUID id, String code, String title, String description, UUID clientId, String client,
                          OrderStatus status, RecordingType type, Priority priority, LocalDate recordingDate,
                          int hours, int price, String priceBand, boolean depositPaid, boolean archived,
                          LocalDateTime createdAt, LocalDateTime updatedAt, long version, List<String> tags) {
        public static Details from(RecordingOrder value) {
            return new Details(value.uuid(), value.code(), value.title(), value.description(), value.client().uuid(),
                    value.client().fullName(), value.status(), value.type(), value.priority(), value.recordingDate(),
                    value.hours(), value.price(), value.priceBand(), value.depositPaid(), value.archived(), value.createdAt(),
                    value.updatedAt(), value.version(), value.tags().stream().sorted().toList());
        }
    }

    public record Filter(@Size(max=200) String q, UUID clientId, OrderStatus status, RecordingType type,
                         Priority priority, Boolean depositPaid, PriceBand priceBand, @Size(max=32) String tag,
                         Archive archive, @Min(1) @Max(12) Integer hours, Comparison comparison) {}
    public record Bulk(@NotEmpty @Size(max=100) Set<@NotNull UUID> ids, @NotNull BulkAction action,
                       OrderStatus status, @Size(max=32) String tag) {}
    public record Failed(UUID id, String message) {}
    public record BulkResult(List<UUID> successful, List<Failed> errors) {}
    public record NoteInput(@NotBlank @Size(max=2000) String body, @NotNull Boolean pinned) {}
    public record Note(UUID id, UUID authorId, String author, String body, boolean pinned,
                       OffsetDateTime createdAt, OffsetDateTime updatedAt) {}
}
