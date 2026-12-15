package com.logpulse.alert.repository;

import com.logpulse.alert.model.AlertRecord;
import java.time.Instant;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AlertRepository extends JpaRepository<AlertRecord, Long> {

    boolean existsByAlertId(String alertId);

    boolean existsByRuleIdAndServiceAndFiredAtAfter(Long ruleId, String service, Instant since);

    long countByStatus(String status);

    @Query("SELECT a FROM AlertRecord a WHERE "
            + "(:status IS NULL OR a.status = :status) AND "
            + "(:severity IS NULL OR a.severity = :severity) AND "
            + "(:service IS NULL OR a.service = :service)")
    Page<AlertRecord> search(@Param("status") String status,
                             @Param("severity") String severity,
                             @Param("service") String service,
                             Pageable pageable);

    @Query("SELECT DISTINCT a.service FROM AlertRecord a ORDER BY a.service")
    List<String> findDistinctServices();
}