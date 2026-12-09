package com.logpulse.processor.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.Instant;

@Entity
@Table(name = "logs",
        uniqueConstraints = @UniqueConstraint(name = "uk_logs_event_id", columnNames = "event_id"),
        indexes = @Index(name = "idx_logs_service_time", columnList = "service, event_time"))
public class LogRecord {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "event_id", nullable = false, length = 36)
    private String eventId;

    @Column(nullable = false, length = 100)
    private String service;

    @Column(nullable = false, length = 10)
    private String level;

    @Column(nullable = false, length = 1000)
    private String message;

    @Column(name = "event_time", nullable = false)
    private Instant eventTime;

    protected LogRecord() {
    }

    public LogRecord(String eventId, String service, String level, String message, Instant eventTime) {
        this.eventId = eventId;
        this.service = service;
        this.level = level;
        this.message = message;
        this.eventTime = eventTime;
    }

    public Long getId() { return id; }
    public String getEventId() { return eventId; }
    public String getService() { return service; }
    public String getLevel() { return level; }
    public String getMessage() { return message; }
    public Instant getEventTime() { return eventTime; }
}