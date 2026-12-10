package com.logpulse.alert.service;

import com.logpulse.alert.model.AlertRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

@Component
public class LogNotifier implements Notifier {

    private static final Logger log = LoggerFactory.getLogger(LogNotifier.class);

    @Override
    public void send(AlertRecord alert) {
        log.warn("ALERT [{}] {} - {}", alert.getSeverity(), alert.getRuleName(), alert.getMessage());
    }
}