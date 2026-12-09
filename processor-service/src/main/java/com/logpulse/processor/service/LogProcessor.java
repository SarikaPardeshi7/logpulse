package com.logpulse.processor.service;

import com.logpulse.processor.model.LogEvent;
import com.logpulse.processor.model.LogRecord;
import com.logpulse.processor.repository.LogRepository;
import java.time.Instant;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

@Service
public class LogProcessor {

    private final LogRepository repository;
    private final ErrorWindowCounter counter;

    public LogProcessor(LogRepository repository, ErrorWindowCounter counter) {
        this.repository = repository;
        this.counter = counter;
    }

    /** Returns true if the log was saved, false if it was a duplicate. */
    public boolean process(LogEvent event) {
        // Idempotency: if we already stored this eventId, do nothing.
        if (repository.existsByEventId(event.eventId())) {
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
            // Two threads saved the same eventId at the same moment. The database unique key stopped it.
            return false;
        }

        if ("ERROR".equals(event.level())) {
            counter.recordError(event.service());
        }
        return true;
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