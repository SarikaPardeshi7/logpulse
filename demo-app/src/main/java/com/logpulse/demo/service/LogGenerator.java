package com.logpulse.demo.service;

import com.logpulse.demo.model.LogEntry;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;
import org.springframework.stereotype.Component;

@Component
public class LogGenerator {

    private static final List<String> SERVICES = List.of(
            "payment-service", "order-service", "user-service", "inventory-service");

    private static final Map<String, List<String>> MESSAGES = Map.of(
            "INFO", List.of("Request completed successfully", "User session started",
                    "Order created", "Cache refreshed"),
            "WARN", List.of("Slow response from database", "Retrying downstream call",
                    "Memory usage above 80 percent"),
            "ERROR", List.of("Database connection timeout", "Payment gateway unavailable",
                    "NullPointerException in request handler", "Failed to publish event"));

    // service name -> time when its outage ends
    private final Map<String, Instant> outages = new ConcurrentHashMap<>();

    public List<String> services() {
        return SERVICES;
    }

    public void startOutage(String service, int seconds) {
        outages.put(service, Instant.now().plusSeconds(seconds));
    }

    public void clearOutages() {
        outages.clear();
    }

    public Map<String, Instant> activeOutages() {
        Instant now = Instant.now();
        outages.entrySet().removeIf(entry -> now.isAfter(entry.getValue()));
        return Map.copyOf(outages);
    }

    public List<LogEntry> generateBatch() {
        List<LogEntry> batch = new ArrayList<>();
        Instant now = Instant.now();

        for (String service : SERVICES) {
            Instant end = outages.get(service);
            boolean outage = end != null && now.isBefore(end);

            // A normal service sends 2 logs per second, a failing one sends 10.
            int count = outage ? 10 : 2;
            for (int i = 0; i < count; i++) {
                String level = outage ? pickOutageLevel() : pickNormalLevel();
                batch.add(new LogEntry(service, level, randomMessage(level), Instant.now().toString()));
            }
        }
        return batch;
    }

    private String pickNormalLevel() {
        int r = ThreadLocalRandom.current().nextInt(100);
        if (r < 90) return "INFO";
        if (r < 98) return "WARN";
        return "ERROR";
    }

    private String pickOutageLevel() {
        int r = ThreadLocalRandom.current().nextInt(100);
        if (r < 80) return "ERROR";
        if (r < 90) return "WARN";
        return "INFO";
    }

    private String randomMessage(String level) {
        List<String> options = MESSAGES.get(level);
        return options.get(ThreadLocalRandom.current().nextInt(options.size()));
    }
}