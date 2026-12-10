package com.logpulse.processor.config;

import com.logpulse.processor.model.Rule;
import com.logpulse.processor.model.RuleType;
import com.logpulse.processor.model.Severity;
import com.logpulse.processor.repository.RuleRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

@Component
public class DefaultRulesSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DefaultRulesSeeder.class);

    private final RuleRepository repository;

    public DefaultRulesSeeder(RuleRepository repository) {
        this.repository = repository;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (repository.count() > 0) {
            return;
        }

        Rule volume = new Rule();
        volume.setName("High error volume");
        volume.setService("*");
        volume.setRuleType(RuleType.THRESHOLD);
        volume.setMinErrors(20);
        volume.setWindowSeconds(60);
        volume.setSeverity(Severity.HIGH);
        volume.setCooldownMinutes(5);
        repository.save(volume);

        Rule spike = new Rule();
        spike.setName("Error rate spike");
        spike.setService("*");
        spike.setRuleType(RuleType.SPIKE);
        spike.setMinErrors(10);
        spike.setWindowSeconds(60);
        spike.setSpikeMultiplier(3);
        spike.setSeverity(Severity.MEDIUM);
        spike.setCooldownMinutes(5);
        repository.save(spike);

        log.info("Created 2 default alert rules");
    }
}