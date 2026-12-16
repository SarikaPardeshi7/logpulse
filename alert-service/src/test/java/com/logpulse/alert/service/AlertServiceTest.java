package com.logpulse.alert.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.logpulse.alert.model.AlertEvent;
import com.logpulse.alert.model.AlertRecord;
import com.logpulse.alert.repository.AlertRepository;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;

@ExtendWith(MockitoExtension.class)
class AlertServiceTest {

    @Mock
    private AlertRepository repository;
    @Mock
    private Notifier notifier;

    private AlertService service;

    @BeforeEach
    void setUp() {
        service = new AlertService(repository, List.of(notifier), new SimpleMeterRegistry());
    }

    private static AlertEvent event() {
        return new AlertEvent("alert-1", 1L, "High error volume", "payment-service", "HIGH",
                "THRESHOLD", "45 errors in 60 seconds", 45, 60, 5, "2026-12-01T10:00:00Z");
    }

    @Test
    void savesAndNotifiesANewAlert() {
        when(repository.existsByAlertId("alert-1")).thenReturn(false);
        when(repository.existsByRuleIdAndServiceAndFiredAtAfter(eq(1L), eq("payment-service"), any(Instant.class)))
                .thenReturn(false);

        AlertService.Result result = service.handle(event());

        assertThat(result).isEqualTo(AlertService.Result.CREATED);
        verify(repository).save(any(AlertRecord.class));
        verify(notifier).send(any(AlertRecord.class));
    }

    @Test
    void ignoresAnAlertIdItHasAlreadySeen() {
        when(repository.existsByAlertId("alert-1")).thenReturn(true);

        AlertService.Result result = service.handle(event());

        assertThat(result).isEqualTo(AlertService.Result.DUPLICATE);
        verify(repository, never()).save(any());
        verify(notifier, never()).send(any());
    }

    @Test
    void suppressesARepeatInsideTheCooldown() {
        when(repository.existsByAlertId("alert-1")).thenReturn(false);
        when(repository.existsByRuleIdAndServiceAndFiredAtAfter(eq(1L), eq("payment-service"), any(Instant.class)))
                .thenReturn(true);

        AlertService.Result result = service.handle(event());

        assertThat(result).isEqualTo(AlertService.Result.SUPPRESSED);
        assertThat(service.suppressedCount()).isEqualTo(1);
        verify(repository, never()).save(any());
        verify(notifier, never()).send(any());
    }

    @Test
    void aFailingNotifierDoesNotStopTheAlert() {
        when(repository.existsByAlertId("alert-1")).thenReturn(false);
        when(repository.existsByRuleIdAndServiceAndFiredAtAfter(eq(1L), anyString(), any(Instant.class)))
                .thenReturn(false);
        doThrow(new RuntimeException("slack is down")).when(notifier).send(any(AlertRecord.class));

        AlertService.Result result = service.handle(event());

        assertThat(result).isEqualTo(AlertService.Result.CREATED);
        verify(repository).save(any(AlertRecord.class));
    }

    @Test
    void treatsADatabaseUniqueKeyViolationAsADuplicate() {
        when(repository.existsByAlertId("alert-1")).thenReturn(false);
        when(repository.existsByRuleIdAndServiceAndFiredAtAfter(eq(1L), anyString(), any(Instant.class)))
                .thenReturn(false);
        when(repository.save(any(AlertRecord.class))).thenThrow(new DataIntegrityViolationException("duplicate"));

        AlertService.Result result = service.handle(event());

        assertThat(result).isEqualTo(AlertService.Result.DUPLICATE);
        verify(notifier, never()).send(any());
    }
}