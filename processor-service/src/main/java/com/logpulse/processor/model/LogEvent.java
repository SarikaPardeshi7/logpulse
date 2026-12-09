package com.logpulse.processor.model;

public record LogEvent(
        String eventId,
        String service,
        String level,
        String message,
        String timestamp) {
}