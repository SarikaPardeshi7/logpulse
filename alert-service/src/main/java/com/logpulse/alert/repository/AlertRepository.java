package com.logpulse.alert.repository;

import com.logpulse.alert.model.AlertRecord;
import java.time.Instant;
import java.util.List;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AlertRepository extends JpaRepository<AlertRecord, Long> {

    boolean existsByAlertId(String alertId);

    boolean existsByRuleIdAndServiceAndFiredAtAfter(Long ruleId, String service, Instant since);

    List<AlertRecord> findAllByOrderByFiredAtDesc(Pageable pageable);

    List<AlertRecord> findByStatusOrderByFiredAtDesc(String status, Pageable pageable);

    long countByStatus(String status);
}