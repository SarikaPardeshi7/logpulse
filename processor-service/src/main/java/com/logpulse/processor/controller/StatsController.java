package com.logpulse.processor.controller;

import com.logpulse.processor.repository.LogRepository;
import com.logpulse.processor.service.ErrorWindowCounter;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/stats")
public class StatsController {

    private final ErrorWindowCounter counter;
    private final LogRepository repository;

    public StatsController(ErrorWindowCounter counter, LogRepository repository) {
        this.counter = counter;
        this.repository = repository;
    }

    @GetMapping("/errors")
    public Map<String, Integer> errors(@RequestParam(defaultValue = "60") int windowSeconds) {
        return counter.countAll(Math.max(1, Math.min(windowSeconds, 600)));
    }

    @GetMapping("/logs/count")
    public Map<String, Long> totalLogs() {
        return Map.of("totalLogs", repository.count());
    }
}