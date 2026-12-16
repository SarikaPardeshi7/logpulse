package com.logpulse.processor.service;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.logpulse.processor.model.Rule;
import com.logpulse.processor.model.RuleType;
import com.logpulse.processor.model.Severity;
import com.logpulse.processor.repository.RuleRepository;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class RuleEvaluatorTest {

    @Mock
    private RuleRepository ruleRepository;
    @Mock
    private ErrorWindowCounter counter;
    @Mock
    private AlertPublisher publisher;
    @InjectMocks
    private RuleEvaluator evaluator;

    private static Rule rule(String service, RuleType type, int minErrors, int window, int multiplier) {
        Rule rule = new Rule();
        rule.setName("test rule");
        rule.setService(service);
        rule.setRuleType(type);
        rule.setMinErrors(minErrors);
        rule.setWindowSeconds(window);
        rule.setSpikeMultiplier(multiplier);
        rule.setSeverity(Severity.HIGH);
        rule.setCooldownMinutes(5);
        return rule;
    }

    @Test
    void thresholdRuleFiresWhenErrorsReachTheLimit() {
        Rule rule = rule("*", RuleType.THRESHOLD, 20, 60, 3);
        when(ruleRepository.findByEnabledTrue()).thenReturn(List.of(rule));
        when(counter.countAll(60)).thenReturn(Map.of("payment-service", 20));

        evaluator.evaluate();

        verify(publisher).publish(eq(rule), eq("payment-service"), eq(20), anyString());
    }

    @Test
    void thresholdRuleStaysQuietBelowTheLimit() {
        Rule rule = rule("*", RuleType.THRESHOLD, 20, 60, 3);
        when(ruleRepository.findByEnabledTrue()).thenReturn(List.of(rule));
        when(counter.countAll(60)).thenReturn(Map.of("payment-service", 19));

        evaluator.evaluate();

        verify(publisher, never()).publish(any(), anyString(), anyInt(), anyString());
    }

    @Test
    void ruleForAnotherServiceIsIgnored() {
        Rule rule = rule("order-service", RuleType.THRESHOLD, 20, 60, 3);
        when(ruleRepository.findByEnabledTrue()).thenReturn(List.of(rule));
        when(counter.countAll(60)).thenReturn(Map.of("payment-service", 50));

        evaluator.evaluate();

        verify(publisher, never()).publish(any(), anyString(), anyInt(), anyString());
    }

    @Test
    void wildcardRuleOnlyFiresForTheServiceOverTheLimit() {
        Rule rule = rule("*", RuleType.THRESHOLD, 20, 60, 3);
        when(ruleRepository.findByEnabledTrue()).thenReturn(List.of(rule));
        when(counter.countAll(60)).thenReturn(Map.of("payment-service", 30, "order-service", 5));

        evaluator.evaluate();

        verify(publisher).publish(eq(rule), eq("payment-service"), eq(30), anyString());
        verify(publisher, never()).publish(any(), eq("order-service"), anyInt(), anyString());
    }

    @Test
    void spikeRuleFiresWhenErrorsAreFarAboveTheRecentAverage() {
        Rule rule = rule("*", RuleType.SPIKE, 10, 60, 3);
        when(ruleRepository.findByEnabledTrue()).thenReturn(List.of(rule));
        when(counter.countAll(60)).thenReturn(Map.of("payment-service", 30));
        // All 30 errors of the last 10 minutes happened in the current window, so the baseline is about zero.
        when(counter.countErrors("payment-service", 600)).thenReturn(30);

        evaluator.evaluate();

        verify(publisher).publish(eq(rule), eq("payment-service"), eq(30), anyString());
    }

    @Test
    void spikeRuleStaysQuietWhenManyErrorsAreNormal() {
        Rule rule = rule("*", RuleType.SPIKE, 10, 60, 3);
        when(ruleRepository.findByEnabledTrue()).thenReturn(List.of(rule));
        when(counter.countAll(60)).thenReturn(Map.of("payment-service", 30));
        // 300 errors earlier means about 33 per window is normal, so 30 is not a spike.
        when(counter.countErrors("payment-service", 600)).thenReturn(330);

        evaluator.evaluate();

        verify(publisher, never()).publish(any(), anyString(), anyInt(), anyString());
    }
}