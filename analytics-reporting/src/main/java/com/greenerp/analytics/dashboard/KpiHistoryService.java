package com.greenerp.analytics.dashboard;

import com.greenerp.analytics.snapshot.KpiValue;
import com.greenerp.analytics.snapshot.KpiValueRepository;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class KpiHistoryService {

    private static final int DEFAULT_DAYS = 30;

    private final KpiValueRepository repository;

    public KpiHistoryService(KpiValueRepository repository) {
        this.repository = repository;
    }

    @Transactional(readOnly = true)
    public List<DashboardDtos.HistoryPoint> history(String metric, String dimension, LocalDate from, LocalDate to) {
        LocalDate end = to != null ? to : LocalDate.now();
        LocalDate start = from != null ? from : end.minusDays(DEFAULT_DAYS);
        Instant startInstant = start.atStartOfDay(ZoneOffset.UTC).toInstant();
        Instant endInstant = end.plusDays(1).atStartOfDay(ZoneOffset.UTC).toInstant();
        List<KpiValue> values = dimension == null || dimension.isBlank()
                ? repository.historyAllDimensions(metric, startInstant, endInstant)
                : repository.historyForDimension(metric, dimension, startInstant, endInstant);
        return values.stream()
                .map(value -> new DashboardDtos.HistoryPoint(
                        value.getSnapshot().getTakenAt(), value.getDimension(), value.getNumericValue(), value.getUnit(),
                        value.getNote()))
                .toList();
    }
}
