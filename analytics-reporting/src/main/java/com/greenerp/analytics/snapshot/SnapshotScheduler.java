package com.greenerp.analytics.snapshot;

import java.time.LocalDate;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class SnapshotScheduler {

    private static final Logger log = LoggerFactory.getLogger(SnapshotScheduler.class);

    private final SnapshotService service;
    private final boolean enabled;

    public SnapshotScheduler(SnapshotService service, @Value("${analytics.snapshot.scheduled:true}") boolean enabled) {
        this.service = service;
        this.enabled = enabled;
    }

    @Scheduled(
            fixedDelayString = "${analytics.snapshot.interval-ms:3600000}",
            initialDelayString = "${analytics.snapshot.initial-delay-ms:30000}")
    public void collect() {
        if (!enabled) {
            return;
        }
        try {
            LocalDate today = LocalDate.now();
            service.refresh(SnapshotTrigger.SCHEDULED, today.withDayOfMonth(1), today);
        } catch (RuntimeException exception) {
            log.error("Échec de la collecte planifiée", exception);
        }
    }
}
