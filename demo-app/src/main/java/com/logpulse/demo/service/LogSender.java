package com.logpulse.demo.service;

import com.logpulse.demo.model.LogBatch;
import com.logpulse.demo.model.LogEntry;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

@Component
public class LogSender {

    private static final Logger log = LoggerFactory.getLogger(LogSender.class);

    private final LogGenerator generator;
    private final RestClient restClient;
    private final String url;
    private final String apiKey;
    private final AtomicLong batchCount = new AtomicLong();

    public LogSender(LogGenerator generator,
                     @Value("${demo.ingestion-url}") String url,
                     @Value("${demo.api-key}") String apiKey) {
        this.generator = generator;
        this.restClient = RestClient.create();
        this.url = url;
        this.apiKey = apiKey;
    }

    @Scheduled(fixedRate = 1000)
    public void sendLogs() {
        List<LogEntry> batch = generator.generateBatch();
        try {
            restClient.post()
                    .uri(url)
                    .header("X-API-Key", apiKey)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(new LogBatch(batch))
                    .retrieve()
                    .toBodilessEntity();

            long count = batchCount.incrementAndGet();
            if (count % 10 == 0) {
                log.info("Sent {} batches so far (last batch: {} logs)", count, batch.size());
            }
        } catch (Exception e) {
            log.warn("Could not send logs to ingestion-service: {}", e.getMessage());
        }
    }
}