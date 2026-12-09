package com.logpulse.processor.consumer;

import com.logpulse.processor.model.LogEvent;
import com.logpulse.processor.service.LogProcessor;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.Acknowledgment;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

@Component
public class LogConsumer {

    private static final Logger log = LoggerFactory.getLogger(LogConsumer.class);

    private final JsonMapper jsonMapper;
    private final LogProcessor processor;

    public LogConsumer(JsonMapper jsonMapper, LogProcessor processor) {
        this.jsonMapper = jsonMapper;
        this.processor = processor;
    }

    @KafkaListener(topics = "${app.kafka.topic.raw}")
    public void onMessage(ConsumerRecord<String, String> record, Acknowledgment ack) {
        LogEvent event;
        try {
            event = jsonMapper.readValue(record.value(), LogEvent.class);
        } catch (RuntimeException e) {
            // Phase 3 only: skip unreadable messages. Phase 5 will send them to a dead-letter topic.
            log.error("Skipping unreadable message at partition {} offset {}",
                    record.partition(), record.offset(), e);
            ack.acknowledge();
            return;
        }

        if (event.eventId() == null || event.service() == null || event.level() == null) {
            log.error("Skipping incomplete message at partition {} offset {}",
                    record.partition(), record.offset());
            ack.acknowledge();
            return;
        }

        processor.process(event);

        // Mark the message as done ONLY after the database save worked.
        ack.acknowledge();
    }
}