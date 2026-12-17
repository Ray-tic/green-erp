package com.greenerp.sustainability.threshold;

import com.greenerp.sustainability.common.BusinessRuleException;
import com.greenerp.sustainability.common.NotFoundException;
import com.greenerp.sustainability.consumption.Consumption;
import com.greenerp.sustainability.consumption.ConsumptionRepository;
import com.greenerp.sustainability.emission.EmissionService;
import com.greenerp.sustainability.waste.WasteRecord;
import com.greenerp.sustainability.waste.WasteRecordRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AlertService {

    private static final Logger log = LoggerFactory.getLogger(AlertService.class);

    private final ThresholdRepository thresholdRepository;
    private final AlertRepository alertRepository;
    private final ConsumptionRepository consumptionRepository;
    private final WasteRecordRepository wasteRepository;
    private final EmissionService emissionService;

    public AlertService(
            ThresholdRepository thresholdRepository,
            AlertRepository alertRepository,
            ConsumptionRepository consumptionRepository,
            WasteRecordRepository wasteRepository,
            EmissionService emissionService) {
        this.thresholdRepository = thresholdRepository;
        this.alertRepository = alertRepository;
        this.consumptionRepository = consumptionRepository;
        this.wasteRepository = wasteRepository;
        this.emissionService = emissionService;
    }

    // Les mesures sont rattachées au mois de leur date de début de période. Une seule alerte existe par
    // seuil et par mois : un nouveau dépassement met à jour la valeur observée au lieu de la dupliquer.
    @Transactional
    public void evaluate(YearMonth month) {
        List<Threshold> thresholds = thresholdRepository.findByActiveTrue();
        if (thresholds.isEmpty()) {
            return;
        }
        LocalDate monthStart = month.atDay(1);
        List<Consumption> consumptions = consumptionRepository.findByPeriodStartBetween(monthStart, month.atEndOfMonth());
        List<WasteRecord> wastes = wasteRepository.findByPeriodStartBetween(monthStart, month.atEndOfMonth());
        for (Threshold threshold : thresholds) {
            BigDecimal observed = observed(threshold, consumptions, wastes);
            if (observed.compareTo(threshold.getLimitValue()) > 0) {
                raise(threshold, monthStart, observed);
            }
        }
    }

    @Transactional(readOnly = true)
    public List<ThresholdDtos.AlertResponse> list(AlertStatus status) {
        List<Alert> alerts = status == null
                ? alertRepository.findAllByOrderByIdDesc()
                : alertRepository.findByStatusOrderByIdDesc(status);
        return alerts.stream().map(ThresholdDtos.AlertResponse::from).toList();
    }

    @Transactional
    public ThresholdDtos.AlertResponse acknowledge(Long id, String user) {
        Alert alert = alertRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Alerte introuvable : " + id));
        if (alert.getStatus() == AlertStatus.ACKNOWLEDGED) {
            throw new BusinessRuleException("Cette alerte a déjà été acquittée");
        }
        alert.setStatus(AlertStatus.ACKNOWLEDGED);
        alert.setAcknowledgedBy(user);
        return ThresholdDtos.AlertResponse.from(alert);
    }

    private BigDecimal observed(Threshold threshold, List<Consumption> consumptions, List<WasteRecord> wastes) {
        List<Consumption> matchingConsumptions = consumptions.stream()
                .filter(consumption -> matchesSite(threshold, consumption.getSite()))
                .toList();
        List<WasteRecord> matchingWastes = wastes.stream()
                .filter(waste -> matchesSite(threshold, waste.getSite()))
                .toList();
        return switch (threshold.getMetric()) {
            case CONSUMPTION -> matchingConsumptions.stream()
                    .filter(consumption -> consumption.getResourceType().getCode().equals(threshold.getSubjectCode()))
                    .map(Consumption::getQuantity)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            case WASTE -> matchingWastes.stream()
                    .filter(waste -> threshold.getSubjectCode() == null
                            || waste.getWasteType().equals(threshold.getSubjectCode()))
                    .map(WasteRecord::getQuantityKg)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            case EMISSIONS -> emissionService.totalEmissions(
                    matchingConsumptions.stream().map(Consumption::getId).toList(),
                    matchingWastes.stream().map(WasteRecord::getId).toList());
        };
    }

    private static boolean matchesSite(Threshold threshold, String site) {
        return threshold.getSite() == null || threshold.getSite().equalsIgnoreCase(site);
    }

    private void raise(Threshold threshold, LocalDate month, BigDecimal observed) {
        Alert alert = alertRepository.findByThresholdIdAndPeriodMonth(threshold.getId(), month).orElseGet(() -> {
            Alert created = new Alert();
            created.setThreshold(threshold);
            created.setPeriodMonth(month);
            created.setStatus(AlertStatus.OPEN);
            return created;
        });
        BigDecimal rounded = observed.setScale(3, RoundingMode.HALF_UP);
        alert.setObservedValue(rounded);
        alert.setLimitValue(threshold.getLimitValue());
        alert.setUnit(threshold.getUnit());
        alert.setMessage(String.format("Seuil « %s » dépassé en %s : %s %s observés pour une limite de %s %s",
                threshold.getName(), YearMonth.from(month),
                rounded.stripTrailingZeros().toPlainString(), threshold.getUnit(),
                threshold.getLimitValue().stripTrailingZeros().toPlainString(), threshold.getUnit()));
        alertRepository.save(alert);
        log.warn("Alerte environnementale : {}", alert.getMessage());
    }
}
