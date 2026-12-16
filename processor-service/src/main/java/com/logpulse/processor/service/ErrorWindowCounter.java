package com.logpulse.processor.service;

import java.time.Clock;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

@Component
public class ErrorWindowCounter {

    // Keep 10 minutes of history. Each entry is the time one ERROR was processed.
    private static final long RETENTION_MS = 10 * 60 * 1000L;

    private final Clock clock;
    private final Map<String, Deque<Long>> errorsByService = new ConcurrentHashMap<>();

    @Autowired
    public ErrorWindowCounter() {
        this(Clock.systemUTC());
    }

    // Tests pass in a clock they control.
    ErrorWindowCounter(Clock clock) {
        this.clock = clock;
    }

    public void registerService(String service) {
        errorsByService.computeIfAbsent(service, key -> new ArrayDeque<>());
    }

    public void recordError(String service) {
        long now = clock.millis();
        Deque<Long> times = errorsByService.computeIfAbsent(service, key -> new ArrayDeque<>());
        synchronized (times) {
            times.addLast(now);
            prune(times, now);
        }
    }

    public int countErrors(String service, int windowSeconds) {
        Deque<Long> times = errorsByService.get(service);
        if (times == null) {
            return 0;
        }
        long now = clock.millis();
        long cutoff = now - windowSeconds * 1000L;
        synchronized (times) {
            prune(times, now);
            int count = 0;
            for (long time : times) {
                if (time >= cutoff) {
                    count++;
                }
            }
            return count;
        }
    }

    public Map<String, Integer> countAll(int windowSeconds) {
        Map<String, Integer> result = new TreeMap<>();
        for (String service : errorsByService.keySet()) {
            result.put(service, countErrors(service, windowSeconds));
        }
        return result;
    }

    private void prune(Deque<Long> times, long now) {
        long oldestAllowed = now - RETENTION_MS;
        while (!times.isEmpty() && times.peekFirst() < oldestAllowed) {
            times.pollFirst();
        }
    }
}