package com.logpulse.processor.config;

import com.logpulse.processor.exception.InvalidLogException;
import org.apache.kafka.common.TopicPartition;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.listener.DeadLetterPublishingRecoverer;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.kafka.support.ExponentialBackOffWithMaxRetries;

@Configuration
public class KafkaErrorConfig {

    @Bean
    public DefaultErrorHandler kafkaErrorHandler(KafkaTemplate<String, String> template,
                                                 @Value("${app.kafka.topic.dlq}") String dlqTopic) {

        // After the last retry, publish the failed message to the dead-letter topic.
        // Partition -1 lets Kafka choose the partition.
        DeadLetterPublishingRecoverer recoverer =
                new DeadLetterPublishingRecoverer(template, (record, ex) -> new TopicPartition(dlqTopic, -1));

        // Retry 3 times, waiting 1s, 2s, 4s between attempts.
        ExponentialBackOffWithMaxRetries backOff = new ExponentialBackOffWithMaxRetries(3);
        backOff.setInitialInterval(1000L);
        backOff.setMultiplier(2.0);
        backOff.setMaxInterval(10000L);

        DefaultErrorHandler handler = new DefaultErrorHandler(recoverer, backOff);

        // Broken messages can never succeed, so skip the retries and go straight to the DLQ.
        handler.addNotRetryableExceptions(InvalidLogException.class);

        // Commit the offset of a message once it has been moved to the DLQ.
        handler.setCommitRecovered(true);
        return handler;
    }
}