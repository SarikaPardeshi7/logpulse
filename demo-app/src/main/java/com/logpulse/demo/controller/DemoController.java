package com.logpulse.demo.controller;

import com.logpulse.demo.service.LogGenerator;
import java.util.Map;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/demo")
public class DemoController {

    private final LogGenerator generator;

    public DemoController(LogGenerator generator) {
        this.generator = generator;
    }

    @PostMapping("/outage")
    public ResponseEntity<Map<String, Object>> startOutage(
            @RequestParam(defaultValue = "payment-service") String service,
            @RequestParam(defaultValue = "30") int seconds) {

        if (!generator.services().contains(service)) {
            return ResponseEntity.badRequest()
                    .body(Map.of("error", "Unknown service", "validServices", generator.services()));
        }
        int safeSeconds = Math.max(1, Math.min(seconds, 600));
        generator.startOutage(service, safeSeconds);
        return ResponseEntity.ok(Map.of("outageStarted", service, "seconds", safeSeconds));
    }

    @PostMapping("/recover")
    public Map<String, String> recover() {
        generator.clearOutages();
        return Map.of("status", "all outages cleared");
    }

    @GetMapping("/status")
    public Map<String, Object> status() {
        return Map.of("services", generator.services(), "activeOutages", generator.activeOutages());
    }
}