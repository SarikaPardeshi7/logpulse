package com.logpulse.alert;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import com.logpulse.alert.model.AlertRecord;
import com.logpulse.alert.repository.AlertRepository;
import java.time.Duration;
import java.util.List;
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
class AlertPipelineIntegrationIT {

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
    private AlertRepository alertRepository;

    private static String alert(String alertId, long ruleId) {
        return String.format("{\"alertId\":\"%s\",\"ruleId\":%d,\"ruleName\":\"Rule %d\","
                + "\"service\":\"it-service\",\"severity\":\"HIGH\",\"ruleType\":\"THRESHOLD\","
                + "\"message\":\"integration test\",\"errorCount\":30,\"windowSeconds\":60,"
                + "\"cooldownMinutes\":5,\"firedAt\":\"2026-12-01T10:00:00Z\"}", alertId, ruleId, ruleId);
    }

    @Test
    void duplicatesAndCooldownRepeatsDoNotCreateExtraAlerts() {
        String key = "it-key"; // one key means one partition, so the order is preserved
        kafkaTemplate.send("alerts", key, alert("it-a1", 1));
        kafkaTemplate.send("alerts", key, alert("it-a1", 1)); // same alert delivered twice
        kafkaTemplate.send("alerts", key, alert("it-a2", 1)); // same rule and service, inside the cooldown
        kafkaTemplate.send("alerts", key, alert("it-b1", 2)); // a different rule, so a new alert

        await().atMost(Duration.ofSeconds(60)).until(() -> alertRepository.existsByAlertId("it-b1"));

        List<String> ids = alertRepository.findAll().stream()
                .filter(a -> "it-service".equals(a.getService()))
                .map(AlertRecord::getAlertId)
                .toList();
        assertThat(ids).containsExactlyInAnyOrder("it-a1", "it-b1");
    }
}