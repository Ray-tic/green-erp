package com.greenerp.sustainability.waste;

import com.greenerp.sustainability.common.BusinessRuleException;
import com.greenerp.sustainability.common.NotFoundException;
import com.greenerp.sustainability.common.PeriodRules;
import com.greenerp.sustainability.common.SpecificationFilters;
import com.greenerp.sustainability.emission.CalculationDtos;
import com.greenerp.sustainability.emission.EmissionCalculation;
import com.greenerp.sustainability.emission.EmissionService;
import com.greenerp.sustainability.emission.EmissionSourceType;
import com.greenerp.sustainability.threshold.AlertService;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class WasteService {

    private final WasteRecordRepository wasteRepository;
    private final RecyclingRecordRepository recyclingRepository;
    private final EmissionService emissionService;
    private final AlertService alertService;

    public WasteService(
            WasteRecordRepository wasteRepository,
            RecyclingRecordRepository recyclingRepository,
            EmissionService emissionService,
            AlertService alertService) {
        this.wasteRepository = wasteRepository;
        this.recyclingRepository = recyclingRepository;
        this.emissionService = emissionService;
        this.alertService = alertService;
    }

    @Transactional
    public WasteDtos.WasteResponse createWaste(WasteDtos.WasteRequest request, String user) {
        PeriodRules.validate(request.periodStart(), request.periodEnd());
        WasteRecord waste = new WasteRecord();
        waste.setWasteType(normalize(request.wasteType()));
        waste.setQuantityKg(request.quantityKg());
        waste.setPeriodStart(request.periodStart());
        waste.setPeriodEnd(request.periodEnd());
        waste.setSite(blankToNull(request.site()));
        waste.setActivity(blankToNull(request.activity()));
        waste.setDataQuality(request.dataQuality());
        waste.setSource(request.source());
        waste.setRecordedBy(user);
        wasteRepository.save(waste);

        EmissionCalculation calculation = emissionService.calculate(EmissionService.inputOf(waste)).orElse(null);
        alertService.evaluate(YearMonth.from(waste.getPeriodStart()));
        return WasteDtos.WasteResponse.from(waste, toDto(calculation));
    }

    @Transactional(readOnly = true)
    public List<WasteDtos.WasteResponse> listWaste(String wasteType, String site, LocalDate from, LocalDate to) {
        Specification<WasteRecord> filter = SpecificationFilters.<WasteRecord>period(from, to, site);
        if (wasteType != null && !wasteType.isBlank()) {
            String type = normalize(wasteType);
            filter = filter.and((root, query, builder) -> builder.equal(root.get("wasteType"), type));
        }
        List<WasteRecord> wastes = wasteRepository.findAll(filter, Sort.by(Sort.Direction.DESC, "periodStart", "id"));
        Map<Long, EmissionCalculation> calculations = emissionService.currentCalculations(
                EmissionSourceType.WASTE, wastes.stream().map(WasteRecord::getId).toList());
        return wastes.stream()
                .map(waste -> WasteDtos.WasteResponse.from(waste, toDto(calculations.get(waste.getId()))))
                .toList();
    }

    @Transactional(readOnly = true)
    public WasteDtos.WasteResponse getWaste(Long id) {
        WasteRecord waste = findWaste(id);
        return WasteDtos.WasteResponse.from(
                waste, toDto(emissionService.current(EmissionSourceType.WASTE, id).orElse(null)));
    }

    @Transactional
    public WasteDtos.WasteResponse recalculateWaste(Long id) {
        WasteRecord waste = findWaste(id);
        EmissionCalculation calculation = emissionService.calculate(EmissionService.inputOf(waste))
                .orElseThrow(() -> new BusinessRuleException(
                        "Aucun facteur d'émission applicable à " + waste.getWasteType() + " au " + waste.getPeriodStart()));
        alertService.evaluate(YearMonth.from(waste.getPeriodStart()));
        return WasteDtos.WasteResponse.from(waste, toDto(calculation));
    }

    @Transactional
    public WasteDtos.RecyclingResponse createRecycling(WasteDtos.RecyclingRequest request, String user) {
        PeriodRules.validate(request.periodStart(), request.periodEnd());
        RecyclingRecord record = new RecyclingRecord();
        record.setWasteType(normalize(request.wasteType()));
        record.setQuantityKg(request.quantityKg());
        record.setTreatment(request.treatment());
        record.setPeriodStart(request.periodStart());
        record.setPeriodEnd(request.periodEnd());
        record.setSite(blankToNull(request.site()));
        record.setActivity(blankToNull(request.activity()));
        record.setDataQuality(request.dataQuality());
        record.setSource(request.source());
        record.setRecordedBy(user);
        return WasteDtos.RecyclingResponse.from(recyclingRepository.save(record));
    }

    @Transactional(readOnly = true)
    public List<WasteDtos.RecyclingResponse> listRecycling(String wasteType, String site, LocalDate from, LocalDate to) {
        Specification<RecyclingRecord> filter = SpecificationFilters.<RecyclingRecord>period(from, to, site);
        if (wasteType != null && !wasteType.isBlank()) {
            String type = normalize(wasteType);
            filter = filter.and((root, query, builder) -> builder.equal(root.get("wasteType"), type));
        }
        return recyclingRepository.findAll(filter, Sort.by(Sort.Direction.DESC, "periodStart", "id")).stream()
                .map(WasteDtos.RecyclingResponse::from)
                .toList();
    }

    private WasteRecord findWaste(Long id) {
        return wasteRepository.findById(id).orElseThrow(() -> new NotFoundException("Déchet introuvable : " + id));
    }

    private static CalculationDtos.Response toDto(EmissionCalculation calculation) {
        return calculation == null ? null : CalculationDtos.Response.from(calculation);
    }

    private static String normalize(String wasteType) {
        return wasteType.trim().toUpperCase(Locale.ROOT);
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
