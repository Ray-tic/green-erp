package com.greenerp.analytics.report;

import java.time.LocalDate;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class MonthlyReportScheduler {

    private static final Logger log = LoggerFactory.getLogger(MonthlyReportScheduler.class);
    private static final String AUTHOR = "scheduler";

    private final ReportService service;
    private final boolean enabled;

    public MonthlyReportScheduler(ReportService service, @Value("${analytics.report.monthly-enabled:true}") boolean enabled) {
        this.service = service;
        this.enabled = enabled;
    }

    @Scheduled(cron = "${analytics.report.monthly-cron:0 0 6 1 * *}")
    public void generatePreviousMonthReport() {
        if (!enabled) {
            return;
        }
        try {
            LocalDate firstOfPreviousMonth = LocalDate.now().minusMonths(1).withDayOfMonth(1);
            service.generate(firstOfPreviousMonth, firstOfPreviousMonth.withDayOfMonth(firstOfPreviousMonth.lengthOfMonth()), AUTHOR);
        } catch (RuntimeException exception) {
            log.error("Échec du rapport mensuel planifié", exception);
        }
    }
}
