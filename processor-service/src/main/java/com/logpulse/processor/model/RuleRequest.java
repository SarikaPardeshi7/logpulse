package com.logpulse.processor.model;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record RuleRequest(
        @NotBlank @Size(max = 100) String name,
        @NotBlank @Size(max = 100) String service,
        @NotNull RuleType ruleType,
        @Min(1) int minErrors,
        @Min(10) @Max(600) int windowSeconds,
        @Min(2) @Max(100) Integer spikeMultiplier,
        @NotNull Severity severity,
        @Min(1) @Max(1440) int cooldownMinutes,
        Boolean enabled) {
}