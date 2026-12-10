package com.logpulse.processor.model;

public record AlertEvent(
        String alertId,
        Long ruleId,
        String ruleName,
        String service,
        String severity,
        String ruleType,
        String message,
        int errorCount,
        int windowSeconds,
        int cooldownMinutes,
        String firedAt) {
}