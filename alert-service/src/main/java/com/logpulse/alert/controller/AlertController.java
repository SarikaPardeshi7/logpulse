package com.logpulse.alert.controller;

import com.logpulse.alert.model.AlertRecord;
import com.logpulse.alert.repository.AlertRepository;
import com.logpulse.alert.service.AlertService;
import java.util.List;
import java.util.Map;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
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

    public record AlertPage(List<AlertRecord> content, int page, int size,
                            long totalElements, int totalPages) {
    }

    private final AlertRepository repository;
    private final AlertService alertService;

    public AlertController(AlertRepository repository, AlertService alertService) {
        this.repository = repository;
        this.alertService = alertService;
    }

    @GetMapping
    public AlertPage list(@RequestParam(name = "status", required = false) String status,
                          @RequestParam(name = "severity", required = false) String severity,
                          @RequestParam(name = "service", required = false) String service,
                          @RequestParam(name = "page", defaultValue = "0") int page,
                          @RequestParam(name = "size", defaultValue = "20") int size) {

        PageRequest request = PageRequest.of(
                Math.max(0, page),
                Math.max(1, Math.min(size, 100)),
                Sort.by(Sort.Direction.DESC, "firedAt"));

        Page<AlertRecord> result = repository.search(
                normalize(status, true), normalize(severity, true), normalize(service, false), request);

        return new AlertPage(result.getContent(), result.getNumber(), result.getSize(),
                result.getTotalElements(), result.getTotalPages());
    }

    @GetMapping("/services")
    public List<String> services() {
        return repository.findDistinctServices();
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

    /** Empty or "ALL" means "no filter". */
    private String normalize(String value, boolean upperCase) {
        if (value == null || value.isBlank() || "ALL".equalsIgnoreCase(value)) {
            return null;
        }
        return upperCase ? value.trim().toUpperCase() : value.trim();
    }
}