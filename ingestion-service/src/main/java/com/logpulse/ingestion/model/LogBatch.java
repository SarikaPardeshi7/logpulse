package com.logpulse.ingestion.model;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import java.util.List;

public record LogBatch(
        @NotEmpty @Size(max = 1000) @Valid List< LogRequest> logs) {
}