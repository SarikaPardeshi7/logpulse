package com.logpulse.ingestion.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.logpulse.ingestion.model.LogLevel;
import com.logpulse.ingestion.model.LogRequest;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.kafka.core.KafkaTemplate;
import tools.jackson.databind.json.JsonMapper;

@ExtendWith(MockitoExtension.class)
class LogProducerTest {

    @Mock
    private KafkaTemplate<String, String> kafkaTemplate;

    private final JsonMapper jsonMapper = JsonMapper.builder().build();

    @Test
    void sendsEachLogToKafkaKeyedByServiceName() {
        when(kafkaTemplate.send(anyString(), anyString(), anyString()))
                .thenReturn(CompletableFuture.completedFuture(null));
        LogProducer producer = new LogProducer(kafkaTemplate, jsonMapper, "logs.raw");

        int sent = producer.publish(List.of(
                new LogRequest("payment-service", LogLevel.ERROR, "Payment failed", null),
                new LogRequest("order-service", LogLevel.INFO, "Order created", Instant.parse("2026-12-01T10:00:00Z"))));

        assertThat(sent).isEqualTo(2);

        ArgumentCaptor<String> keys = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> values = ArgumentCaptor.forClass(String.class);
        verify(kafkaTemplate, times(2)).send(eq("logs.raw"), keys.capture(), values.capture());

        assertThat(keys.getAllValues()).containsExactly("payment-service", "order-service");
        assertThat(values.getAllValues().get(0))
                .contains("\"service\":\"payment-service\"")
                .contains("\"level\":\"ERROR\"")
                .contains("\"eventId\":\"");
        assertThat(values.getAllValues().get(1)).contains("2026-12-01T10:00:00Z");
    }

    @Test
    void givesEveryEventItsOwnId() {
        when(kafkaTemplate.send(anyString(), anyString(), anyString()))
                .thenReturn(CompletableFuture.completedFuture(null));
        LogProducer producer = new LogProducer(kafkaTemplate, jsonMapper, "logs.raw");
        LogRequest same = new LogRequest("payment-service", LogLevel.INFO, "Same message",
                Instant.parse("2026-12-01T10:00:00Z"));

        producer.publish(List.of(same, same));

        ArgumentCaptor<String> values = ArgumentCaptor.forClass(String.class);
        verify(kafkaTemplate, times(2)).send(eq("logs.raw"), anyString(), values.capture());
        assertThat(values.getAllValues().get(0)).isNotEqualTo(values.getAllValues().get(1));
    }
}