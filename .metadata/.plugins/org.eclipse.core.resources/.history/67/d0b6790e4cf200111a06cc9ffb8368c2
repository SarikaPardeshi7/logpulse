package com.logpulse.ingestion.service;

import com.logpulse.ingestion.model.LogEvent;
import com.logpulse.ingestion.model.LogRequest;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;
import tools.jackson.databind.json.JsonMapper;

@Service
public class LogProducer {

    private static final Logger log = LoggerFactory.getLogger(LogProducer.class);

    private final KafkaTemplate<String, String> kafkaTemplate;
    private final JsonMapper jsonMapper;
    private final String topic;

    public LogProducer(KafkaTemplate<String, String> kafkaTemplate,
                       JsonMapper jsonMapper,
                       @Value("${app.kafka.topic.raw}") String topic) {
        this.kafkaTemplate = kafkaTemplate;
        this.jsonMapper = jsonMapper;
        this.topic = topic;
    }

    public int publish(List<LogRequest> requests) {
        for (LogRequest request : requests) {
            Instant time = request.timestamp() != null ? request.timestamp() : Instant.now();
            LogEvent event = new LogEvent(
                    UUID.randomUUID().toString(),
                    request.service(),
                    request.level(),
                    request.message(),
                    time.toString());

            String json = jsonMapper.writeValueAsString(event);

            // The service name is the key, so all logs of one service go to the same partition.
            kafkaTemplate.send(topic, event.service(), json)
                    .whenComplete((result, ex) -> {
                        if (ex != null) {
                            log.error("Failed to send event {}", event.eventId(), ex);
                        }
                    });
        }
        return requests.size();
    }
}