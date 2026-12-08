package com.logpulse.demo.model;

import java.util.List;

public record LogBatch(List<LogEntry> logs) {
}