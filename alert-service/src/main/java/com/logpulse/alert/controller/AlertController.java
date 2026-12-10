package com.logpulse.alert.controller;

import com.logpulse.alert.model.AlertRecord;
import com.logpulse.alert.repository.AlertRepository;
import com.logpulse.alert.service.AlertService;
import java.util.List;
import java.util.Map;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/alerts")
public class AlertController {

    private final AlertRepository repository;
    private final AlertService alertService;

    public AlertController(AlertRepository repository, AlertService alertService) {
        this.repository = repository;
        this.alertService = alertService;
    }

    @GetMapping
    public List<AlertRecord> list(@RequestParam(name = "status", required = false) String status,
                                  @RequestParam(name = "size", defaultValue = "50") int size) {
        PageRequest page = PageRequest.of(0, Math.max(1, Math.min(size, 200)));
        if (status == null || status.isBlank()) {
            return repository.findAllByOrderByFiredAtDesc(page);
        }
        return repository.findByStatusOrderByFiredAtDesc(status.toUpperCase(), page);
    }

    @PatchMapping("/{id}/ack")
    public ResponseEntity<AlertRecord> acknowledge(@PathVariable("id") Long id) {
        return repository.findById(id)
                .map(alert -> {
                    alert.setStatus("ACKNOWLEDGED");
                    return ResponseEntity.ok(repository.save(alert));
                })
                .orElse(ResponseEntity.notFound().build());
    }

    @GetMapping("/stats")
    public Map<String, Long> stats() {
        return Map.of(
                "totalAlerts", repository.count(),
                "openAlerts", repository.countByStatus("OPEN"),
                "suppressedDuplicates", alertService.suppressedCount());
    }
}