package com.logpulse.ingestion.controller;

import com.logpulse.ingestion.model.LogBatch;
import com.logpulse.ingestion.service.LogProducer;
import jakarta.validation.Valid;
import java.util.Map;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/logs")
public class LogController {

    private final LogProducer producer;

    public LogController(LogProducer producer) {
        this.producer = producer;
    }

    @PostMapping
    public ResponseEntity<Map<String, Object>> ingest(@Valid @RequestBody LogBatch batch) {
        int count = producer.publish(batch.logs());
        return ResponseEntity.accepted().body(Map.of("accepted", count));
    }
}