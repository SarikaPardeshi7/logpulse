package com.logpulse.alert.config;

import com.logpulse.alert.exception.InvalidAlertException;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import org.apache.kafka.common.TopicPartition;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.listener.ConsumerRecordRecoverer;
import org.springframework.kafka.listener.DeadLetterPublishingRecoverer;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.kafka.support.ExponentialBackOffWithMaxRetries;

@Configuration
public class KafkaErrorConfig {

    @Bean
    public DefaultErrorHandler kafkaErrorHandler(KafkaTemplate<String, String> template,
                                                 @Value("${app.kafka.topic.dlq}") String dlqTopic,
                                                 MeterRegistry registry) {

        // Sends a failed message to the dead-letter topic.
        DeadLetterPublishingRecoverer publisher =
                new DeadLetterPublishingRecoverer(template, (record, ex) -> new TopicPartition(dlqTopic, -1));

        // Counts each dead-letter message, then sends it.
        Counter dlqCounter = registry.counter("logpulse.dlq.messages", "topic", dlqTopic);
        ConsumerRecordRecoverer recoverer = (record, ex) -> {
            dlqCounter.increment();
            publisher.accept(record, ex);
        };

        ExponentialBackOffWithMaxRetries backOff = new ExponentialBackOffWithMaxRetries(3);
        backOff.setInitialInterval(1000L);
        backOff.setMultiplier(2.0);
        backOff.setMaxInterval(10000L);

        DefaultErrorHandler handler = new DefaultErrorHandler(recoverer, backOff);
        handler.addNotRetryableExceptions(InvalidAlertException.class);
        handler.setCommitRecovered(true);
        return handler;
    }
}