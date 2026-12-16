package com.logpulse.demo.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.logpulse.demo.model.LogEntry;
import java.util.List;
import org.junit.jupiter.api.Test;

class LogGeneratorTest {

    private final LogGenerator generator = new LogGenerator();

    private static long countFor(List<LogEntry> batch, String service) {
        return batch.stream().filter(log -> log.service().equals(service)).count();
    }

    @Test
    void healthyServicesSendTwoLogsEachPerBatch() {
        List<LogEntry> batch = generator.generateBatch();

        assertThat(batch).hasSize(8);
        generator.services().forEach(service -> assertThat(countFor(batch, service)).isEqualTo(2));
    }

    @Test
    void anOutageMakesOneServiceMuchNoisier() {
        generator.startOutage("payment-service", 30);

        List<LogEntry> batch = generator.generateBatch();

        assertThat(countFor(batch, "payment-service")).isEqualTo(10);
        assertThat(countFor(batch, "order-service")).isEqualTo(2);
        assertThat(batch).hasSize(16);
    }

    @Test
    void anOutageProducesMostlyErrors() {
        generator.startOutage("payment-service", 60);

        long paymentErrors = 0;
        long orderErrors = 0;
        for (int i = 0; i < 20; i++) {
            List<LogEntry> batch = generator.generateBatch();
            paymentErrors += batch.stream()
                    .filter(l -> l.service().equals("payment-service") && l.level().equals("ERROR")).count();
            orderErrors += batch.stream()
                    .filter(l -> l.service().equals("order-service") && l.level().equals("ERROR")).count();
        }

        assertThat(paymentErrors).isGreaterThan(100);
        assertThat(orderErrors).isLessThan(20);
    }

    @Test
    void recoverEndsAllOutages() {
        generator.startOutage("payment-service", 30);
        generator.clearOutages();

        assertThat(generator.activeOutages()).isEmpty();
        assertThat(generator.generateBatch()).hasSize(8);
    }

    @Test
    void activeOutagesListsTheRunningOutage() {
        generator.startOutage("user-service", 30);

        assertThat(generator.activeOutages()).containsKey("user-service");
    }
}