package com.greenerp.sustainability.consumption;

import com.greenerp.sustainability.common.BusinessRuleException;
import com.greenerp.sustainability.common.NotFoundException;
import com.greenerp.sustainability.common.PeriodRules;
import com.greenerp.sustainability.common.SpecificationFilters;
import com.greenerp.sustainability.emission.CalculationDtos;
import com.greenerp.sustainability.emission.EmissionCalculation;
import com.greenerp.sustainability.emission.EmissionService;
import com.greenerp.sustainability.emission.EmissionSourceType;
import com.greenerp.sustainability.resource.ResourceType;
import com.greenerp.sustainability.resource.ResourceTypeRepository;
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
public class ConsumptionService {

    private final ConsumptionRepository repository;
    private final ResourceTypeRepository resourceTypeRepository;
    private final EmissionService emissionService;
    private final AlertService alertService;

    public ConsumptionService(
            ConsumptionRepository repository,
            ResourceTypeRepository resourceTypeRepository,
            EmissionService emissionService,
            AlertService alertService) {
        this.repository = repository;
        this.resourceTypeRepository = resourceTypeRepository;
        this.emissionService = emissionService;
        this.alertService = alertService;
    }

    @Transactional
    public ConsumptionDtos.Response create(ConsumptionDtos.Request request, String user) {
        PeriodRules.validate(request.periodStart(), request.periodEnd());
        String code = request.resourceTypeCode().trim().toUpperCase(Locale.ROOT);
        ResourceType type = resourceTypeRepository.findByCode(code)
                .orElseThrow(() -> new NotFoundException("Type de ressource introuvable : " + code));
        if (!type.isActive()) {
            throw new BusinessRuleException("Le type de ressource « " + code + " » est désactivé");
        }
        Consumption consumption = new Consumption();
        consumption.setResourceType(type);
        consumption.setQuantity(request.quantity());
        consumption.setUnit(type.getUnit());
        consumption.setPeriodStart(request.periodStart());
        consumption.setPeriodEnd(request.periodEnd());
        consumption.setSite(blankToNull(request.site()));
        consumption.setActivity(blankToNull(request.activity()));
        consumption.setDataQuality(request.dataQuality());
        consumption.setSource(request.source());
        consumption.setRecordedBy(user);
        repository.save(consumption);

        EmissionCalculation calculation = emissionService.calculate(EmissionService.inputOf(consumption)).orElse(null);
        alertService.evaluate(YearMonth.from(consumption.getPeriodStart()));
        return ConsumptionDtos.Response.from(consumption, toDto(calculation));
    }

    @Transactional(readOnly = true)
    public List<ConsumptionDtos.Response> list(String resourceTypeCode, String site, LocalDate from, LocalDate to) {
        Specification<Consumption> filter = SpecificationFilters.<Consumption>period(from, to, site);
        if (resourceTypeCode != null && !resourceTypeCode.isBlank()) {
            String code = resourceTypeCode.trim().toUpperCase(Locale.ROOT);
            filter = filter.and((root, query, builder) -> builder.equal(root.get("resourceType").get("code"), code));
        }
        List<Consumption> consumptions = repository.findAll(filter, Sort.by(Sort.Direction.DESC, "periodStart", "id"));
        Map<Long, EmissionCalculation> calculations = emissionService.currentCalculations(
                EmissionSourceType.CONSUMPTION, consumptions.stream().map(Consumption::getId).toList());
        return consumptions.stream()
                .map(consumption -> ConsumptionDtos.Response.from(consumption, toDto(calculations.get(consumption.getId()))))
                .toList();
    }

    @Transactional(readOnly = true)
    public ConsumptionDtos.Response get(Long id) {
        Consumption consumption = find(id);
        return ConsumptionDtos.Response.from(
                consumption,
                toDto(emissionService.current(EmissionSourceType.CONSUMPTION, id).orElse(null)));
    }

    @Transactional
    public ConsumptionDtos.Response recalculate(Long id) {
        Consumption consumption = find(id);
        EmissionCalculation calculation = emissionService.calculate(EmissionService.inputOf(consumption))
                .orElseThrow(() -> new BusinessRuleException("Aucun facteur d'émission applicable à "
                        + consumption.getResourceType().getCode() + " au " + consumption.getPeriodStart()));
        alertService.evaluate(YearMonth.from(consumption.getPeriodStart()));
        return ConsumptionDtos.Response.from(consumption, toDto(calculation));
    }

    private Consumption find(Long id) {
        return repository.findById(id).orElseThrow(() -> new NotFoundException("Consommation introuvable : " + id));
    }

    private static CalculationDtos.Response toDto(EmissionCalculation calculation) {
        return calculation == null ? null : CalculationDtos.Response.from(calculation);
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
