package com.logpulse.alert.consumer;

import com.logpulse.alert.exception.InvalidAlertException;
import com.logpulse.alert.model.AlertEvent;
import com.logpulse.alert.service.AlertService;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.Acknowledgment;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

@Component
public class AlertConsumer {

    private final JsonMapper jsonMapper;
    private final AlertService alertService;

    public AlertConsumer(JsonMapper jsonMapper, AlertService alertService) {
        this.jsonMapper = jsonMapper;
        this.alertService = alertService;
    }

    @KafkaListener(topics = "${app.kafka.topic.alerts}")
    public void onMessage(ConsumerRecord<String, String> record, Acknowledgment ack) {
        AlertEvent event;
        try {
            event = jsonMapper.readValue(record.value(), AlertEvent.class);
        } catch (RuntimeException e) {
            throw new InvalidAlertException("Unreadable alert at partition "
                    + record.partition() + " offset " + record.offset(), e);
        }

        if (event.alertId() == null || event.ruleId() == null || event.service() == null) {
            throw new InvalidAlertException("Incomplete alert at partition "
                    + record.partition() + " offset " + record.offset());
        }

        alertService.handle(event);
        ack.acknowledge();
    }
}