package com.logpulse.processor.repository;

import com.logpulse.processor.model.LogRecord;
import org.springframework.data.jpa.repository.JpaRepository;

public interface LogRepository extends JpaRepository<LogRecord, Long> {

    boolean existsByEventId(String eventId);
}