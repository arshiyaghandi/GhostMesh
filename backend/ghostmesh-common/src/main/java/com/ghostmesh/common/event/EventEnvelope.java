package com.ghostmesh.common.event;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.time.Instant;
import java.util.UUID;

public record EventEnvelope<T>(
        @NotNull UUID eventId,
        @NotBlank String schemaVersion,
        @NotBlank String correlationId,
        @NotNull UUID organizationId,
        @NotNull UUID environmentId,
        @NotNull Instant occurredAt,
        @NotNull @Valid T payload
) {
    public static final String CURRENT_SCHEMA_VERSION = "1.0";

    public static <T> EventEnvelope<T> of(
            String correlationId,
            UUID organizationId,
            UUID environmentId,
            T payload
    ) {
        return new EventEnvelope<>(
                UUID.randomUUID(),
                CURRENT_SCHEMA_VERSION,
                correlationId != null && !correlationId.isBlank() ? correlationId : UUID.randomUUID().toString(),
                organizationId,
                environmentId,
                Instant.now(),
                payload
        );
    }
}
