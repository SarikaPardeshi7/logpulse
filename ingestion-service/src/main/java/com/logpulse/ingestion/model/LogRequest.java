package com.logpulse.ingestion.model;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;

public record LogRequest(
        @NotBlank String service,
        @NotNull LogLevel level,
        @NotBlank String message,
        Instant timestamp) {
}