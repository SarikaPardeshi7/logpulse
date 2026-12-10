package com.logpulse.alert.model;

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
@Table(name = "alerts",
        uniqueConstraints = @UniqueConstraint(name = "uk_alerts_alert_id", columnNames = "alert_id"),
        indexes = @Index(name = "idx_alerts_rule_service_time", columnList = "rule_id, service, fired_at"))
public class AlertRecord {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "alert_id", nullable = false, length = 36)
    private String alertId;

    @Column(name = "rule_id", nullable = false)
    private Long ruleId;

    @Column(name = "rule_name", nullable = false, length = 100)
    private String ruleName;

    @Column(nullable = false, length = 100)
    private String service;

    @Column(nullable = false, length = 20)
    private String severity;

    @Column(name = "rule_type", nullable = false, length = 20)
    private String ruleType;

    @Column(nullable = false, length = 500)
    private String message;

    @Column(name = "error_count", nullable = false)
    private int errorCount;

    @Column(name = "window_seconds", nullable = false)
    private int windowSeconds;

    @Column(name = "fired_at", nullable = false)
    private Instant firedAt;

    @Column(nullable = false, length = 20)
    private String status = "OPEN";

    protected AlertRecord() {
    }

    public AlertRecord(AlertEvent event, Instant firedAt) {
        this.alertId = event.alertId();
        this.ruleId = event.ruleId();
        this.ruleName = event.ruleName();
        this.service = event.service();
        this.severity = event.severity();
        this.ruleType = event.ruleType();
        this.message = event.message() == null ? "" : event.message();
        this.errorCount = event.errorCount();
        this.windowSeconds = event.windowSeconds();
        this.firedAt = firedAt;
    }

    public Long getId() { return id; }
    public String getAlertId() { return alertId; }
    public Long getRuleId() { return ruleId; }
    public String getRuleName() { return ruleName; }
    public String getService() { return service; }
    public String getSeverity() { return severity; }
    public String getRuleType() { return ruleType; }
    public String getMessage() { return message; }
    public int getErrorCount() { return errorCount; }
    public int getWindowSeconds() { return windowSeconds; }
    public Instant getFiredAt() { return firedAt; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
}