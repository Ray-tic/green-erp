package com.greenerp.sustainability.emission;

import com.greenerp.sustainability.common.DataQuality;
import com.greenerp.sustainability.consumption.Consumption;
import com.greenerp.sustainability.consumption.ConsumptionRepository;
import com.greenerp.sustainability.waste.WasteRecord;
import com.greenerp.sustainability.waste.WasteRecordRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class EmissionService {

    public static final String METHOD = "QUANTITY_X_EMISSION_FACTOR_V1";
    private static final String WASTE_UNIT = "kg";
    private static final int RESULT_SCALE = 3;

    private static final Logger log = LoggerFactory.getLogger(EmissionService.class);

    private final EmissionFactorRepository factorRepository;
    private final EmissionCalculationRepository calculationRepository;
    private final ConsumptionRepository consumptionRepository;
    private final WasteRecordRepository wasteRepository;

    public EmissionService(
            EmissionFactorRepository factorRepository,
            EmissionCalculationRepository calculationRepository,
            ConsumptionRepository consumptionRepository,
            WasteRecordRepository wasteRepository) {
        this.factorRepository = factorRepository;
        this.calculationRepository = calculationRepository;
        this.consumptionRepository = consumptionRepository;
        this.wasteRepository = wasteRepository;
    }

    public static EmissionInput inputOf(Consumption consumption) {
        return new EmissionInput(
                EmissionSourceType.CONSUMPTION,
                consumption.getId(),
                ActivityType.RESOURCE,
                consumption.getResourceType().getCode(),
                consumption.getQuantity(),
                consumption.getUnit(),
                consumption.getDataQuality(),
                consumption.getPeriodStart());
    }

    public static EmissionInput inputOf(WasteRecord waste) {
        return new EmissionInput(
                EmissionSourceType.WASTE,
                waste.getId(),
                ActivityType.WASTE,
                waste.getWasteType(),
                waste.getQuantityKg(),
                WASTE_UNIT,
                waste.getDataQuality(),
                waste.getPeriodStart());
    }

    // Retourne vide quand aucun facteur n'est applicable : l'absence de calcul n'est jamais transformée en zéro.
    // L'ancien calcul est conservé (marqué remplacé) pour garder l'historique des résultats.
    @Transactional
    public Optional<EmissionCalculation> calculate(EmissionInput input) {
        List<EmissionFactor> applicable = factorRepository.findApplicable(
                input.activityType(), input.subjectCode(), input.referenceDate());
        if (applicable.isEmpty()) {
            return Optional.empty();
        }
        EmissionFactor factor = applicable.get(0);
        if (!factor.getUnit().equals(input.unit())) {
            throw new IllegalStateException("Le facteur " + factor.getId() + " est exprimé en " + factor.getUnit()
                    + " alors que la donnée est en " + input.unit());
        }
        calculationRepository
                .findBySourceTypeAndSourceIdAndSupersededAtIsNull(input.sourceType(), input.sourceId())
                .ifPresent(previous -> {
                    previous.setSupersededAt(Instant.now());
                    calculationRepository.flush();
                });

        EmissionCalculation calculation = new EmissionCalculation();
        calculation.setSourceType(input.sourceType());
        calculation.setSourceId(input.sourceId());
        calculation.setInputQuantity(input.quantity());
        calculation.setInputUnit(input.unit());
        calculation.setInputDataQuality(input.dataQuality());
        calculation.setFactor(factor);
        calculation.setFactorValue(factor.getValueKgCo2ePerUnit());
        calculation.setFactorUnit(factor.getUnit());
        calculation.setFactorSource(factor.getSource());
        calculation.setFactorValidFrom(factor.getValidFrom());
        calculation.setResultKgCo2e(
                input.quantity().multiply(factor.getValueKgCo2ePerUnit()).setScale(RESULT_SCALE, RoundingMode.HALF_UP));
        calculation.setEstimate(input.dataQuality() != DataQuality.VERIFIED);
        calculation.setMethod(METHOD);
        return Optional.of(calculationRepository.save(calculation));
    }

    @Transactional(readOnly = true)
    public Optional<EmissionCalculation> current(EmissionSourceType sourceType, Long sourceId) {
        return calculationRepository.findBySourceTypeAndSourceIdAndSupersededAtIsNull(sourceType, sourceId);
    }

    @Transactional(readOnly = true)
    public Map<Long, EmissionCalculation> currentCalculations(EmissionSourceType sourceType, Collection<Long> sourceIds) {
        if (sourceIds.isEmpty()) {
            return Map.of();
        }
        return calculationRepository.findBySourceTypeAndSourceIdInAndSupersededAtIsNull(sourceType, sourceIds).stream()
                .collect(Collectors.toMap(EmissionCalculation::getSourceId, Function.identity()));
    }

    @Transactional(readOnly = true)
    public BigDecimal totalEmissions(Collection<Long> consumptionIds, Collection<Long> wasteIds) {
        return currentCalculations(EmissionSourceType.CONSUMPTION, consumptionIds).values().stream()
                .map(EmissionCalculation::getResultKgCo2e)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .add(currentCalculations(EmissionSourceType.WASTE, wasteIds).values().stream()
                        .map(EmissionCalculation::getResultKgCo2e)
                        .reduce(BigDecimal.ZERO, BigDecimal::add));
    }

    @Transactional(readOnly = true)
    public List<CalculationDtos.Response> history(EmissionSourceType sourceType, Long sourceId) {
        return calculationRepository.findBySourceTypeAndSourceIdOrderByIdDesc(sourceType, sourceId).stream()
                .map(CalculationDtos.Response::from)
                .toList();
    }

    // Parcourt tout en mémoire : suffisant pour un usage PME et démonstration, à remplacer par une requête
    // dédiée si le volume de données augmente.
    @Transactional
    public CalculationDtos.RecalculationResult recalculateMissing() {
        int calculated = 0;
        int stillWithoutFactor = 0;

        List<Consumption> consumptions = consumptionRepository.findAll();
        Set<Long> consumptionsWithCalculation = currentCalculations(
                EmissionSourceType.CONSUMPTION, consumptions.stream().map(Consumption::getId).toList()).keySet();
        for (Consumption consumption : consumptions) {
            if (!consumptionsWithCalculation.contains(consumption.getId())) {
                if (calculate(inputOf(consumption)).isPresent()) {
                    calculated++;
                } else {
                    stillWithoutFactor++;
                }
            }
        }

        List<WasteRecord> wastes = wasteRepository.findAll();
        Set<Long> wastesWithCalculation = currentCalculations(
                EmissionSourceType.WASTE, wastes.stream().map(WasteRecord::getId).toList()).keySet();
        for (WasteRecord waste : wastes) {
            if (!wastesWithCalculation.contains(waste.getId())) {
                if (calculate(inputOf(waste)).isPresent()) {
                    calculated++;
                } else {
                    stillWithoutFactor++;
                }
            }
        }
        log.info("Recalcul des émissions manquantes : {} calculées, {} toujours sans facteur", calculated, stillWithoutFactor);
        return new CalculationDtos.RecalculationResult(calculated, stillWithoutFactor);
    }
}
