package com.logpulse.processor.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.logpulse.processor.model.LogEvent;
import com.logpulse.processor.model.LogRecord;
import com.logpulse.processor.repository.LogRepository;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;

@ExtendWith(MockitoExtension.class)
class LogProcessorTest {

    @Mock
    private LogRepository repository;
    @Mock
    private ErrorWindowCounter counter;

    private SimpleMeterRegistry registry;
    private LogProcessor processor;

    @BeforeEach
    void setUp() {
        registry = new SimpleMeterRegistry();
        processor = new LogProcessor(repository, counter, registry);
    }

    private static LogEvent event(String id, String level, String timestamp) {
        return new LogEvent(id, "payment-service", level, "something happened", timestamp);
    }

    private double count(String result) {
        return registry.counter("logpulse.logs.processed", "result", result).count();
    }

    @Test
    void savesANewErrorLogAndCountsItInTheWindow() {
        when(repository.existsByEventId("evt-1")).thenReturn(false);

        boolean saved = processor.process(event("evt-1", "ERROR", "2026-12-01T10:00:00Z"));

        assertThat(saved).isTrue();
        ArgumentCaptor<LogRecord> captor = ArgumentCaptor.forClass(LogRecord.class);
        verify(repository).save(captor.capture());
        assertThat(captor.getValue().getEventId()).isEqualTo("evt-1");
        verify(counter).recordError("payment-service");
        assertThat(count("saved")).isEqualTo(1.0);
    }

    @Test
    void savesAnInfoLogWithoutCountingItAsAnError() {
        when(repository.existsByEventId("evt-2")).thenReturn(false);

        boolean saved = processor.process(event("evt-2", "INFO", "2026-12-01T10:00:00Z"));

        assertThat(saved).isTrue();
        verify(counter, never()).recordError(anyString());
    }

    @Test
    void skipsAnEventThatWasAlreadyStored() {
        when(repository.existsByEventId("evt-3")).thenReturn(true);

        boolean saved = processor.process(event("evt-3", "ERROR", "2026-12-01T10:00:00Z"));

        assertThat(saved).isFalse();
        verify(repository, never()).save(any());
        verify(counter, never()).recordError(anyString());
        assertThat(count("duplicate")).isEqualTo(1.0);
    }

    @Test
    void treatsADatabaseUniqueKeyViolationAsADuplicate() {
        when(repository.existsByEventId("evt-4")).thenReturn(false);
        when(repository.save(any(LogRecord.class))).thenThrow(new DataIntegrityViolationException("duplicate"));

        boolean saved = processor.process(event("evt-4", "ERROR", "2026-12-01T10:00:00Z"));

        assertThat(saved).isFalse();
        verify(counter, never()).recordError(anyString());
        assertThat(count("duplicate")).isEqualTo(1.0);
    }

    @Test
    void stillSavesALogWithAnUnreadableTimestamp() {
        when(repository.existsByEventId("evt-5")).thenReturn(false);

        boolean saved = processor.process(event("evt-5", "INFO", "not-a-date"));

        assertThat(saved).isTrue();
        verify(repository).save(any(LogRecord.class));
    }
}