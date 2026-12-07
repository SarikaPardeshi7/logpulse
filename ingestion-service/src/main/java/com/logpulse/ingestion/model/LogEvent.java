package com.logpulse.ingestion.model;

public record LogEvent(
        String eventId,
        String service,
        LogLevel level,
        String message,
        String timestamp) {
}