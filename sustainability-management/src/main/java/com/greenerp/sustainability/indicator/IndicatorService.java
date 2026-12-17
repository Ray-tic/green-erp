package com.greenerp.sustainability.indicator;

import com.greenerp.sustainability.common.BusinessRuleException;
import com.greenerp.sustainability.common.DataQuality;
import com.greenerp.sustainability.consumption.Consumption;
import com.greenerp.sustainability.consumption.ConsumptionRepository;
import com.greenerp.sustainability.emission.EmissionCalculation;
import com.greenerp.sustainability.emission.EmissionService;
import com.greenerp.sustainability.emission.EmissionSourceType;
import com.greenerp.sustainability.purchase.PurchaseEmission;
import com.greenerp.sustainability.purchase.PurchaseEmissionRepository;
import com.greenerp.sustainability.purchase.PurchaseEmissionStatus;
import com.greenerp.sustainability.waste.RecyclingRecord;
import com.greenerp.sustainability.waste.RecyclingRecordRepository;
import com.greenerp.sustainability.waste.WasteRecord;
import com.greenerp.sustainability.waste.WasteRecordRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

// Les enregistrements sont rattachés à la période par leur date de début (les réceptions d'achat par leur date
// de réception). Les émissions ne sont jamais complétées par zéro : sans aucun calcul disponible, elles valent
// null et le nombre d'enregistrements non calculés est publié à côté du total. Les émissions d'achats sont
// présentées séparément : elles ne sont pas rattachées à un site ni à une activité.
@Service
public class IndicatorService {

    private static final String WASTE_UNIT = "kg";
    private static final String EMISSIONS_UNIT = "kgCO2e";

    private final ConsumptionRepository consumptionRepository;
    private final WasteRecordRepository wasteRepository;
    private final RecyclingRecordRepository recyclingRepository;
    private final PurchaseEmissionRepository purchaseRepository;
    private final EmissionService emissionService;

    public IndicatorService(
            ConsumptionRepository consumptionRepository,
            WasteRecordRepository wasteRepository,
            RecyclingRecordRepository recyclingRepository,
            PurchaseEmissionRepository purchaseRepository,
            EmissionService emissionService) {
        this.consumptionRepository = consumptionRepository;
        this.wasteRepository = wasteRepository;
        this.recyclingRepository = recyclingRepository;
        this.purchaseRepository = purchaseRepository;
        this.emissionService = emissionService;
    }

    @Transactional(readOnly = true)
    public IndicatorDtos.Summary summary(LocalDate from, LocalDate to, String site, String activity) {
        if (to.isBefore(from)) {
            throw new BusinessRuleException("La date de fin doit être postérieure ou égale à la date de début");
        }
        boolean filtered = hasText(site) || hasText(activity);
        List<Consumption> consumptions = consumptionRepository.findByPeriodStartBetween(from, to).stream()
                .filter(consumption -> matches(site, consumption.getSite()) && matches(activity, consumption.getActivity()))
                .toList();
        List<WasteRecord> wastes = wasteRepository.findByPeriodStartBetween(from, to).stream()
                .filter(waste -> matches(site, waste.getSite()) && matches(activity, waste.getActivity()))
                .toList();
        List<RecyclingRecord> recyclings = recyclingRepository.findByPeriodStartBetween(from, to).stream()
                .filter(recycling -> matches(site, recycling.getSite()) && matches(activity, recycling.getActivity()))
                .toList();
        List<PurchaseEmission> purchases = filtered ? List.of() : purchaseRepository.findByReceivedOnBetween(from, to);

        Map<Long, EmissionCalculation> consumptionCalculations = emissionService.currentCalculations(
                EmissionSourceType.CONSUMPTION, consumptions.stream().map(Consumption::getId).toList());
        Map<Long, EmissionCalculation> wasteCalculations = emissionService.currentCalculations(
                EmissionSourceType.WASTE, wastes.stream().map(WasteRecord::getId).toList());

        Map<YearMonth, Bucket> monthly = new TreeMap<>();
        Bucket total = new Bucket();
        Map<String, String> units = new TreeMap<>();
        Set<String> factorSources = new LinkedHashSet<>();
        boolean estimates = false;

        for (Consumption consumption : consumptions) {
            EmissionCalculation calculation = consumptionCalculations.get(consumption.getId());
            units.put(consumption.getResourceType().getCode(), consumption.getUnit());
            for (Bucket bucket : buckets(monthly, total, consumption.getPeriodStart())) {
                bucket.addConsumption(consumption, calculation);
            }
            if (calculation != null) {
                factorSources.add(calculation.getFactorSource());
                estimates |= calculation.isEstimate();
            }
        }
        for (WasteRecord waste : wastes) {
            EmissionCalculation calculation = wasteCalculations.get(waste.getId());
            for (Bucket bucket : buckets(monthly, total, waste.getPeriodStart())) {
                bucket.addWaste(waste, calculation);
            }
            if (calculation != null) {
                factorSources.add(calculation.getFactorSource());
                estimates |= calculation.isEstimate();
            }
        }
        for (RecyclingRecord recycling : recyclings) {
            for (Bucket bucket : buckets(monthly, total, recycling.getPeriodStart())) {
                bucket.addRecycling(recycling);
            }
        }
        for (PurchaseEmission purchase : purchases) {
            for (Bucket bucket : buckets(monthly, total, purchase.getReceivedOn())) {
                bucket.addPurchase(purchase);
            }
            estimates |= Boolean.TRUE.equals(purchase.getEstimate());
        }

        List<IndicatorDtos.Period> periods = monthly.entrySet().stream()
                .map(entry -> entry.getValue().toPeriod(entry.getKey().toString()))
                .toList();
        return new IndicatorDtos.Summary(
                from, to, site, activity, units, WASTE_UNIT, EMISSIONS_UNIT, estimates, factorSources,
                total.toPeriod(from + " / " + to), periods, warnings(total, filtered));
    }

    private static List<Bucket> buckets(Map<YearMonth, Bucket> monthly, Bucket total, LocalDate date) {
        return List.of(monthly.computeIfAbsent(YearMonth.from(date), month -> new Bucket()), total);
    }

    private static boolean hasText(String value) {
        return value != null && !value.isBlank();
    }

    private static boolean matches(String filter, String value) {
        return !hasText(filter) || filter.trim().equalsIgnoreCase(value);
    }

    private static List<String> warnings(Bucket total, boolean filtered) {
        List<String> warnings = new ArrayList<>();
        if (total.waste.signum() > 0 && total.recycled.compareTo(total.waste) > 0) {
            warnings.add("Les quantités recyclées dépassent les déchets déclarés sur la période : données à vérifier");
        }
        if (total.withoutCalculation > 0) {
            warnings.add(total.withoutCalculation
                    + " enregistrement(s) sans calcul d'émissions : le total des émissions est partiel");
        }
        if (total.purchaseWithoutData > 0) {
            warnings.add(total.purchaseWithoutData
                    + " réception(s) d'achat sans donnée environnementale du fournisseur : les émissions d'achats sont partielles");
        }
        if (filtered) {
            warnings.add("Les émissions d'achats ne sont rattachées ni à un site ni à une activité : exclues de cette vue filtrée");
        }
        return warnings;
    }

    private static final class Bucket {

        private final Map<String, BigDecimal> consumption = new TreeMap<>();
        private BigDecimal waste = BigDecimal.ZERO;
        private BigDecimal recycled = BigDecimal.ZERO;
        private BigDecimal emissions = BigDecimal.ZERO;
        private BigDecimal purchaseEmissions = BigDecimal.ZERO;
        private long calculated;
        private long withoutCalculation;
        private long notVerified;
        private long purchaseCalculated;
        private long purchaseWithoutData;

        void addConsumption(Consumption record, EmissionCalculation calculation) {
            consumption.merge(record.getResourceType().getCode(), record.getQuantity(), BigDecimal::add);
            track(record.getDataQuality(), calculation);
        }

        void addWaste(WasteRecord record, EmissionCalculation calculation) {
            waste = waste.add(record.getQuantityKg());
            track(record.getDataQuality(), calculation);
        }

        void addRecycling(RecyclingRecord record) {
            recycled = recycled.add(record.getQuantityKg());
            if (record.getDataQuality() != DataQuality.VERIFIED) {
                notVerified++;
            }
        }

        void addPurchase(PurchaseEmission purchase) {
            if (purchase.getStatus() == PurchaseEmissionStatus.CALCULATED) {
                purchaseCalculated++;
                purchaseEmissions = purchaseEmissions.add(purchase.getResultKgCo2e());
            } else {
                purchaseWithoutData++;
            }
        }

        private void track(DataQuality quality, EmissionCalculation calculation) {
            if (quality != DataQuality.VERIFIED) {
                notVerified++;
            }
            if (calculation == null) {
                withoutCalculation++;
            } else {
                calculated++;
                emissions = emissions.add(calculation.getResultKgCo2e());
            }
        }

        IndicatorDtos.Period toPeriod(String label) {
            BigDecimal rate = waste.signum() == 0
                    ? null
                    : recycled.multiply(BigDecimal.valueOf(100)).divide(waste, 1, RoundingMode.HALF_UP);
            return new IndicatorDtos.Period(
                    label, consumption, waste, recycled, rate, calculated == 0 ? null : emissions,
                    withoutCalculation, notVerified,
                    purchaseCalculated == 0 ? null : purchaseEmissions, purchaseWithoutData);
        }
    }
}
