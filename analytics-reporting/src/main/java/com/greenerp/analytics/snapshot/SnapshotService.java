package com.greenerp.analytics.snapshot;

import com.greenerp.analytics.collect.CollectionResult;
import com.greenerp.analytics.collect.KpiDraft;
import com.greenerp.analytics.collect.SectionCollector;
import com.greenerp.analytics.common.BusinessRuleException;
import com.greenerp.analytics.source.SourceUnavailableException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

// La collecte n'est pas transactionnelle : aucune connexion à la base n'est retenue pendant les appels HTTP.
// Seule l'écriture finale de l'instantané se fait dans une transaction (SnapshotStore).
@Service
public class SnapshotService {

    private static final Logger log = LoggerFactory.getLogger(SnapshotService.class);

    private final List<SectionCollector> collectors;
    private final SnapshotStore store;

    public SnapshotService(List<SectionCollector> collectors, SnapshotStore store) {
        this.collectors = collectors;
        this.store = store;
    }

    public SnapshotDtos.Response refresh(SnapshotTrigger trigger, LocalDate from, LocalDate to) {
        if (to.isBefore(from)) {
            throw new BusinessRuleException("La date de fin doit être postérieure ou égale à la date de début");
        }
        LocalDate today = LocalDate.now();
        List<CollectionResult> results = new ArrayList<>();
        for (SectionCollector collector : collectors) {
            results.add(collect(collector, from, to, today));
        }
        return store.save(trigger, from, to, results);
    }

    private CollectionResult collect(SectionCollector collector, LocalDate from, LocalDate to, LocalDate today) {
        LocalDate sectionFrom = collector.pointInTime() ? today : from;
        LocalDate sectionTo = collector.pointInTime() ? today : to;
        try {
            List<KpiDraft> kpis = collector.collect(from, to);
            return CollectionResult.available(collector, kpis, sectionFrom, sectionTo);
        } catch (SourceUnavailableException exception) {
            log.warn("Section {} indisponible : {}", collector.section(), exception.getMessage());
            return CollectionResult.unavailable(collector, exception.getMessage(), sectionFrom, sectionTo);
        } catch (RuntimeException exception) {
            log.error("Réponse inattendue pour la section {}", collector.section(), exception);
            return CollectionResult.unavailable(
                    collector, "Réponse inattendue du service " + collector.source(), sectionFrom, sectionTo);
        }
    }
}
