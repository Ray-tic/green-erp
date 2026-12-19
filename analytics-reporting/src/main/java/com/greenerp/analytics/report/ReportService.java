package com.greenerp.analytics.report;

import com.greenerp.analytics.snapshot.SnapshotDtos;
import com.greenerp.analytics.snapshot.SnapshotService;
import com.greenerp.analytics.snapshot.SnapshotTrigger;
import java.time.LocalDate;
import org.springframework.stereotype.Service;

@Service
public class ReportService {

    private final SnapshotService snapshotService;
    private final ReportStore reportStore;

    public ReportService(SnapshotService snapshotService, ReportStore reportStore) {
        this.snapshotService = snapshotService;
        this.reportStore = reportStore;
    }

    // Un rapport s'appuie toujours sur une collecte fraîche : il est daté et ne mélange pas d'anciennes valeurs.
    public ReportDtos.Response generate(LocalDate from, LocalDate to, String author) {
        LocalDate today = LocalDate.now();
        LocalDate start = from != null ? from : today.withDayOfMonth(1);
        LocalDate end = to != null ? to : today;
        SnapshotDtos.Response snapshot = snapshotService.refresh(SnapshotTrigger.REPORT, start, end);
        return reportStore.create(snapshot.id(), start, end, author);
    }
}
