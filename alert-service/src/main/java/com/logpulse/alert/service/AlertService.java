package com.logpulse.alert.service;

import com.logpulse.alert.model.AlertEvent;
import com.logpulse.alert.model.AlertRecord;
import com.logpulse.alert.repository.AlertRepository;
import io.micrometer.core.instrument.MeterRegistry;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

@Service
public class AlertService {

    public enum Result { CREATED, DUPLICATE, SUPPRESSED }

    private static final Logger log = LoggerFactory.getLogger(AlertService.class);

    private final AlertRepository repository;
    private final List<Notifier> notifiers;
    private final MeterRegistry registry;
    private final AtomicLong suppressed = new AtomicLong();

    public AlertService(AlertRepository repository, List<Notifier> notifiers, MeterRegistry registry) {
        this.repository = repository;
        this.notifiers = notifiers;
        this.registry = registry;
    }

    public Result handle(AlertEvent event) {
        Result result = decide(event);
        registry.counter("logpulse.alerts.handled", "result", result.name().toLowerCase()).increment();
        return result;
    }

    private Result decide(AlertEvent event) {
        // 1. Same alert event delivered twice by Kafka? Ignore it (idempotency).
        if (repository.existsByAlertId(event.alertId())) {
            return Result.DUPLICATE;
        }

        // 2. Cooldown: was there already an alert for this rule and service recently?
        Instant since = Instant.now().minus(Duration.ofMinutes(event.cooldownMinutes()));
        if (repository.existsByRuleIdAndServiceAndFiredAtAfter(event.ruleId(), event.service(), since)) {
            suppressed.incrementAndGet();
            return Result.SUPPRESSED;
        }

        // 3. New alert: save it, then tell people.
        AlertRecord record = new AlertRecord(event, Instant.now());
        try {
            repository.save(record);
        } catch (DataIntegrityViolationException duplicate) {
            return Result.DUPLICATE;
        }

        for (Notifier notifier : notifiers) {
            try {
                notifier.send(record);
            } catch (Exception e) {
                // A failing notification must not stop the pipeline.
                log.error("Notifier {} failed", notifier.getClass().getSimpleName(), e);
            }
        }
        return Result.CREATED;
    }

    public long suppressedCount() {
        return suppressed.get();
    }
}