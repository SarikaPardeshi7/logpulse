package com.logpulse.processor.service;

import com.logpulse.processor.model.AlertEvent;
import com.logpulse.processor.model.Rule;
import java.time.Instant;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;
import tools.jackson.databind.json.JsonMapper;

@Service
public class AlertPublisher {

    private static final Logger log = LoggerFactory.getLogger(AlertPublisher.class);

    private final KafkaTemplate<String, String> kafkaTemplate;
    private final JsonMapper jsonMapper;
    private final String topic;

    public AlertPublisher(KafkaTemplate<String, String> kafkaTemplate,
                          JsonMapper jsonMapper,
                          @Value("${app.kafka.topic.alerts}") String topic) {
        this.kafkaTemplate = kafkaTemplate;
        this.jsonMapper = jsonMapper;
        this.topic = topic;
    }

    public void publish(Rule rule, String service, int errors, String message) {
        AlertEvent event = new AlertEvent(
                UUID.randomUUID().toString(),
                rule.getId(),
                rule.getName(),
                service,
                rule.getSeverity().name(),
                rule.getRuleType().name(),
                message,
                errors,
                rule.getWindowSeconds(),
                rule.getCooldownMinutes(),
                Instant.now().toString());

        String json = jsonMapper.writeValueAsString(event);

        // Key = rule + service, so repeats of the same alert always go to the same partition.
        kafkaTemplate.send(topic, rule.getId() + ":" + service, json);
        log.info("Alert event published: [{}] {}", rule.getName(), message);
    }
}