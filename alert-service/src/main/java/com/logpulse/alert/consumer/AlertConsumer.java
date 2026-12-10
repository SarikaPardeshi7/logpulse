package com.logpulse.alert.consumer;

import com.logpulse.alert.model.AlertEvent;
import com.logpulse.alert.service.AlertService;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.Acknowledgment;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

@Component
public class AlertConsumer {

    private static final Logger log = LoggerFactory.getLogger(AlertConsumer.class);

    private final JsonMapper jsonMapper;
    private final AlertService alertService;

    public AlertConsumer(JsonMapper jsonMapper, AlertService alertService) {
        this.jsonMapper = jsonMapper;
        this.alertService = alertService;
    }

    @KafkaListener(topics = "${app.kafka.topic.alerts}")
    public void onMessage(ConsumerRecord<String, String> record, Acknowledgment ack) {
        try {
            AlertEvent event = jsonMapper.readValue(record.value(), AlertEvent.class);
            if (event.alertId() == null || event.ruleId() == null || event.service() == null) {
                log.error("Skipping incomplete alert at partition {} offset {}", record.partition(), record.offset());
            } else {
                alertService.handle(event);
            }
        } catch (RuntimeException e) {
            // Phase 5 will send unreadable messages to a dead-letter topic.
            log.error("Skipping unreadable alert at partition {} offset {}", record.partition(), record.offset(), e);
        }
        ack.acknowledge();
    }
}