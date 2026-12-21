package com.greenerp.analytics.report;

import com.greenerp.analytics.common.NotFoundException;
import com.greenerp.analytics.snapshot.KpiValueRepository;
import com.greenerp.analytics.snapshot.Snapshot;
import com.greenerp.analytics.snapshot.SnapshotRepository;
import com.greenerp.analytics.snapshot.SnapshotSectionRepository;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class ReportStore {

    private static final String BYTE_ORDER_MARK = "\uFEFF";

    private final ReportRepository reportRepository;
    private final SnapshotRepository snapshotRepository;
    private final SnapshotSectionRepository sectionRepository;
    private final KpiValueRepository kpiRepository;

    public ReportStore(
            ReportRepository reportRepository,
            SnapshotRepository snapshotRepository,
            SnapshotSectionRepository sectionRepository,
            KpiValueRepository kpiRepository) {
        this.reportRepository = reportRepository;
        this.snapshotRepository = snapshotRepository;
        this.sectionRepository = sectionRepository;
        this.kpiRepository = kpiRepository;
    }

    @Transactional
    public ReportDtos.Response create(Long snapshotId, LocalDate from, LocalDate to, String author) {
        Snapshot snapshot = snapshotRepository.findById(snapshotId)
                .orElseThrow(() -> new NotFoundException("Instantané introuvable : " + snapshotId));
        String content = ReportCsvBuilder.build(
                snapshot,
                sectionRepository.findBySnapshotIdOrderByIdAsc(snapshotId),
                kpiRepository.findBySnapshotIdOrderBySectionAscMetricAscDimensionAsc(snapshotId),
                Instant.now(),
                author);
        Report report = new Report();
        report.setPeriodFrom(from);
        report.setPeriodTo(to);
        report.setFileName("greenerp-rapport-" + from + "_" + to + "-" + snapshotId + ".csv");
        report.setContent(content);
        report.setSnapshotId(snapshotId);
        report.setCreatedBy(author);
        return ReportDtos.Response.from(reportRepository.save(report));
    }

    @Transactional(readOnly = true)
    public List<ReportDtos.Response> list() {
        return reportRepository.findAllByOrderByIdDesc().stream().map(ReportDtos.Response::from).toList();
    }

    @Transactional(readOnly = true)
    public ReportDtos.Response find(Long id) {
        return ReportDtos.Response.from(findEntity(id));
    }

    @Transactional(readOnly = true)
    public ReportDtos.Download download(Long id) {
        Report report = findEntity(id);
        return new ReportDtos.Download(report.getFileName(), (BYTE_ORDER_MARK + report.getContent()).getBytes(StandardCharsets.UTF_8));
    }

    @Transactional(readOnly = true)
    public ReportDtos.Download downloadPdf(Long id) {
        Report report = findEntity(id);
        Snapshot snapshot = snapshotRepository.findById(report.getSnapshotId())
                .orElseThrow(() -> new NotFoundException("Instantané introuvable : " + report.getSnapshotId()));
        byte[] pdf = ReportPdfBuilder.build(
                snapshot,
                sectionRepository.findBySnapshotIdOrderByIdAsc(snapshot.getId()),
                kpiRepository.findBySnapshotIdOrderBySectionAscMetricAscDimensionAsc(snapshot.getId()),
                report.getCreatedAt(),
                report.getCreatedBy());
        return new ReportDtos.Download(report.getFileName().replaceAll("\\.csv$", ".pdf"), pdf);
    }

    private Report findEntity(Long id) {
        return reportRepository.findById(id).orElseThrow(() -> new NotFoundException("Rapport introuvable : " + id));
    }
}
