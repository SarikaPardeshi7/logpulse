package com.logpulse.processor.controller;

import com.logpulse.processor.model.Rule;
import com.logpulse.processor.model.RuleRequest;
import com.logpulse.processor.repository.RuleRepository;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/rules")
public class RuleController {

    private final RuleRepository repository;

    public RuleController(RuleRepository repository) {
        this.repository = repository;
    }

    @GetMapping
    public List<Rule> list() {
        return repository.findAll();
    }

    @GetMapping("/{id}")
    public ResponseEntity<Rule> get(@PathVariable("id") Long id) {
        return repository.findById(id)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @PostMapping
    public ResponseEntity<Rule> create(@Valid @RequestBody RuleRequest request) {
        Rule rule = new Rule();
        apply(rule, request);
        return ResponseEntity.status(HttpStatus.CREATED).body(repository.save(rule));
    }

    @PutMapping("/{id}")
    public ResponseEntity<Rule> update(@PathVariable("id") Long id, @Valid @RequestBody RuleRequest request) {
        return repository.findById(id)
                .map(rule -> {
                    apply(rule, request);
                    return ResponseEntity.ok(repository.save(rule));
                })
                .orElse(ResponseEntity.notFound().build());
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable("id") Long id) {
        if (!repository.existsById(id)) {
            return ResponseEntity.notFound().build();
        }
        repository.deleteById(id);
        return ResponseEntity.noContent().build();
    }

    private void apply(Rule rule, RuleRequest request) {
        rule.setName(request.name());
        rule.setService(request.service());
        rule.setRuleType(request.ruleType());
        rule.setMinErrors(request.minErrors());
        rule.setWindowSeconds(request.windowSeconds());
        rule.setSpikeMultiplier(request.spikeMultiplier() != null ? request.spikeMultiplier() : 3);
        rule.setSeverity(request.severity());
        rule.setCooldownMinutes(request.cooldownMinutes());
        rule.setEnabled(request.enabled() == null || request.enabled());
    }
}