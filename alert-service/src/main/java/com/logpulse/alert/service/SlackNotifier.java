package com.logpulse.alert.service;

import com.logpulse.alert.model.AlertRecord;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

@Component
@ConditionalOnExpression("!'${alert.slack.webhook-url:}'.isBlank()")
public class SlackNotifier implements Notifier {

    private final RestClient restClient = RestClient.create();
    private final String webhookUrl;

    public SlackNotifier(@Value("${alert.slack.webhook-url}") String webhookUrl) {
        this.webhookUrl = webhookUrl;
    }

    @Override
    public void send(AlertRecord alert) {
        String text = "[" + alert.getSeverity() + "] " + alert.getRuleName() + ": " + alert.getMessage();
        restClient.post()
                .uri(webhookUrl)
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("text", text))
                .retrieve()
                .toBodilessEntity();
    }
}