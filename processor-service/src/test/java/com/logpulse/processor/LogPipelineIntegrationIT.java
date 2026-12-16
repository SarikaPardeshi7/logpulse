package com.logpulse.processor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import com.logpulse.processor.repository.LogRepository;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.ConsumerRecords;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.kafka.KafkaContainer;
import org.testcontainers.mysql.MySQLContainer;
import org.testcontainers.utility.DockerImageName;

@SpringBootTest
@Testcontainers
class LogPipelineIntegrationIT {

    @Container
    static final KafkaContainer KAFKA = new KafkaContainer(DockerImageName.parse("apache/kafka:3.9.1"));
    
    @Container
    static final MySQLContainer MYSQL = new MySQLContainer(DockerImageName.parse("mysql:8.4"));

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        registry.add("spring.kafka.bootstrap-servers", KAFKA::getBootstrapServers);
        registry.add("spring.datasource.url",
                () -> MYSQL.getJdbcUrl() + "?allowPublicKeyRetrieval=true&useSSL=false");
        registry.add("spring.datasource.username", MYSQL::getUsername);
        registry.add("spring.datasource.password", MYSQL::getPassword);
    }

    @Autowired
    private KafkaTemplate<String, String> kafkaTemplate;

    @Autowired
    private LogRepository logRepository;

    private static String event(String id, String level) {
        return "{\"eventId\":\"" + id + "\",\"service\":\"it-service\",\"level\":\"" + level
                + "\",\"message\":\"integration test\",\"timestamp\":\"2026-12-01T10:00:00Z\"}";
    }

    @Test
    void aMessageDeliveredTwiceIsStoredOnce() {
        String duplicate = event("it-evt-1", "ERROR");
        kafkaTemplate.send("logs.raw", "it-service", duplicate);
        kafkaTemplate.send("logs.raw", "it-service", duplicate);
        // Same key means same partition, so this marker is processed after both copies.
        kafkaTemplate.send("logs.raw", "it-service", event("it-evt-marker", "INFO"));

        await().atMost(Duration.ofSeconds(60))
                .until(() -> logRepository.existsByEventId("it-evt-marker"));

        long copies = logRepository.findAll().stream()
                .filter(log -> "it-evt-1".equals(log.getEventId()))
                .count();
        assertThat(copies).isEqualTo(1);
    }

    @Test
    void anUnreadableMessageEndsUpInTheDeadLetterTopic() {
        String poison = "this is not json";
        kafkaTemplate.send("logs.raw", "it-service", poison);

        Map<String, Object> props = Map.of(
                ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, KAFKA.getBootstrapServers(),
                ConsumerConfig.GROUP_ID_CONFIG, "it-dlq-" + UUID.randomUUID(),
                ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest",
                ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class,
                ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class);

        try (KafkaConsumer<String, String> consumer = new KafkaConsumer<>(props)) {
            consumer.subscribe(List.of("logs.dlq"));
            await().atMost(Duration.ofSeconds(60)).pollInSameThread().until(() -> {
                ConsumerRecords<String, String> records = consumer.poll(Duration.ofMillis(500));
                for (ConsumerRecord<String, String> record : records) {
                    if (poison.equals(record.value())) {
                        return true;
                    }
                }
                return false;
            });
        }
    }
}