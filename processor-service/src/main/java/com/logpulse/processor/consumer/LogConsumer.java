package com.logpulse.processor.consumer;

import com.logpulse.processor.exception.InvalidLogException;
import com.logpulse.processor.model.LogEvent;
import com.logpulse.processor.service.LogProcessor;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.Acknowledgment;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

@Component
public class LogConsumer {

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
            throw new InvalidLogException("Unreadable message at partition "
                    + record.partition() + " offset " + record.offset(), e);
        }

        if (event.eventId() == null || event.service() == null || event.level() == null) {
            throw new InvalidLogException("Incomplete message at partition "
                    + record.partition() + " offset " + record.offset());
        }

        // If saving fails (for example the database is down), the exception goes to the
        // error handler, which retries and finally sends the message to the DLQ.
        processor.process(event);

        ack.acknowledge();
    }
}