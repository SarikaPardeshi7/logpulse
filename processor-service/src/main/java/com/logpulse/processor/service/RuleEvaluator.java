package com.logpulse.processor.service;

import com.logpulse.processor.model.Rule;
import com.logpulse.processor.model.RuleType;
import com.logpulse.processor.repository.RuleRepository;
import java.util.Locale;
import java.util.Map;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class RuleEvaluator {

    // The window counter keeps 10 minutes of history.
    private static final int HISTORY_SECONDS = 600;

    private final RuleRepository ruleRepository;
    private final ErrorWindowCounter counter;
    private final AlertPublisher publisher;

    public RuleEvaluator(RuleRepository ruleRepository,
                         ErrorWindowCounter counter,
                         AlertPublisher publisher) {
        this.ruleRepository = ruleRepository;
        this.counter = counter;
        this.publisher = publisher;
    }

    @Scheduled(fixedDelayString = "${app.rules.evaluation-interval-ms:5000}")
    public void evaluate() {
        for (Rule rule : ruleRepository.findByEnabledTrue()) {
            Map<String, Integer> errorsByService = counter.countAll(rule.getWindowSeconds());

            for (Map.Entry<String, Integer> entry : errorsByService.entrySet()) {
                String service = entry.getKey();
                int errors = entry.getValue();

                boolean serviceMatches = "*".equals(rule.getService()) || rule.getService().equals(service);
                if (!serviceMatches || errors < rule.getMinErrors()) {
                    continue;
                }

                if (rule.getRuleType() == RuleType.SPIKE) {
                    double baseline = Math.max(baselinePerWindow(service, rule.getWindowSeconds(), errors), 1.0);
                    if (errors < rule.getSpikeMultiplier() * baseline) {
                        continue;
                    }
                    String message = String.format(Locale.ROOT,
                            "%s had %d errors in %d seconds, about %.1f times its recent average of %.1f",
                            service, errors, rule.getWindowSeconds(), errors / baseline, baseline);
                    publisher.publish(rule, service, errors, message);
                } else {
                    String message = String.format(Locale.ROOT,
                            "%s had %d errors in the last %d seconds (limit %d)",
                            service, errors, rule.getWindowSeconds(), rule.getMinErrors());
                    publisher.publish(rule, service, errors, message);
                }
            }
        }
    }

    /** Average errors per window over the 10 minutes before the current window. */
    private double baselinePerWindow(String service, int windowSeconds, int currentErrors) {
        int total = counter.countErrors(service, HISTORY_SECONDS);
        double windows = (double) (HISTORY_SECONDS - windowSeconds) / windowSeconds;
        if (windows <= 0) {
            return 0;
        }
        return Math.max(total - currentErrors, 0) / windows;
    }
}