package com.greenerp.analytics.collect;

import com.greenerp.analytics.snapshot.SectionType;
import java.time.LocalDate;
import java.util.List;

public interface SectionCollector {

    SectionType section();

    String source();

    List<KpiDraft> collect(LocalDate from, LocalDate to);

    // Un indicateur « à la date de collecte » (stock, commandes) ne dépend pas de la période demandée.
    default boolean pointInTime() {
        return true;
    }
}
