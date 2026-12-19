package com.greenerp.analytics.report;

import java.time.Instant;
import java.time.LocalDate;

public final class ReportDtos {

    private ReportDtos() {
    }

    public record Request(LocalDate from, LocalDate to) {
    }

    public record Response(
            Long id,
            String fileName,
            LocalDate periodFrom,
            LocalDate periodTo,
            Long snapshotId,
            String createdBy,
            Instant createdAt,
            int sizeBytes) {

        public static Response from(Report report) {
            return new Response(
                    report.getId(),
                    report.getFileName(),
                    report.getPeriodFrom(),
                    report.getPeriodTo(),
                    report.getSnapshotId(),
                    report.getCreatedBy(),
                    report.getCreatedAt(),
                    report.getContent().getBytes(java.nio.charset.StandardCharsets.UTF_8).length);
        }
    }

    public record Download(String fileName, byte[] bytes) {
    }
}
