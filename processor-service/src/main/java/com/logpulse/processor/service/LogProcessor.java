package com.logpulse.processor.service;

import com.logpulse.processor.model.LogEvent;
import com.logpulse.processor.model.LogRecord;
import com.logpulse.processor.repository.LogRepository;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import java.time.Instant;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

@Service
public class LogProcessor {

    private final LogRepository repository;
    private final ErrorWindowCounter counter;
    private final MeterRegistry registry;
    private final Timer timer;

    public LogProcessor(LogRepository repository, ErrorWindowCounter counter, MeterRegistry registry) {
        this.repository = repository;
        this.counter = counter;
        this.registry = registry;
        this.timer = Timer.builder("logpulse.logs.processing.time")
                .description("Time taken to process one log event")
                .register(registry);
    }

    /** Returns true if the log was saved, false if it was a duplicate. */
    public boolean process(LogEvent event) {
        Timer.Sample sample = Timer.start(registry);
        try {
            return doProcess(event);
        } finally {
            sample.stop(timer);
        }
    }

    private boolean doProcess(LogEvent event) {
        // Idempotency: if we already stored this eventId, do nothing.
        if (repository.existsByEventId(event.eventId())) {
            count("duplicate");
            return false;
        }
        try {
            repository.save(new LogRecord(
                    event.eventId(),
                    event.service(),
                    event.level(),
                    truncate(event.message(), 1000),
                    parseTime(event.timestamp())));
        } catch (DataIntegrityViolationException duplicate) {
            // Two threads saved the same eventId at the same moment. The unique key stopped it.
            count("duplicate");
            return false;
        }

        counter.registerService(event.service());
        if ("ERROR".equals(event.level())) {
            counter.recordError(event.service());
        }
        count("saved");
        return true;
    }

    private void count(String result) {
        registry.counter("logpulse.logs.processed", "result", result).increment();
    }

    private Instant parseTime(String text) {
        try {
            return Instant.parse(text);
        } catch (Exception e) {
            return Instant.now();
        }
    }

    private String truncate(String text, int max) {
        if (text == null) {
            return "";
        }
        return text.length() <= max ? text : text.substring(0, max);
    }
}