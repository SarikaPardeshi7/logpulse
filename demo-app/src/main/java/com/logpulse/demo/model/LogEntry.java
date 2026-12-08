package com.logpulse.demo.model;

public record LogEntry(String service, String level, String message, String timestamp) {
}