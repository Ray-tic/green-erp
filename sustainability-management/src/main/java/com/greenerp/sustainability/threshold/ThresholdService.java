package com.greenerp.sustainability.threshold;

import com.greenerp.sustainability.common.BusinessRuleException;
import com.greenerp.sustainability.common.NotFoundException;
import com.greenerp.sustainability.resource.ResourceType;
import com.greenerp.sustainability.resource.ResourceTypeRepository;
import java.time.YearMonth;
import java.util.List;
import java.util.Locale;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ThresholdService {

    private static final String WASTE_UNIT = "kg";
    private static final String EMISSIONS_UNIT = "kgCO2e";

    private final ThresholdRepository repository;
    private final ResourceTypeRepository resourceTypeRepository;
    private final AlertService alertService;

    public ThresholdService(
            ThresholdRepository repository, ResourceTypeRepository resourceTypeRepository, AlertService alertService) {
        this.repository = repository;
        this.resourceTypeRepository = resourceTypeRepository;
        this.alertService = alertService;
    }

    @Transactional(readOnly = true)
    public List<ThresholdDtos.Response> list() {
        return repository.findAllByOrderByIdDesc().stream().map(ThresholdDtos.Response::from).toList();
    }

    @Transactional
    public ThresholdDtos.Response create(ThresholdDtos.Request request) {
        String subject = request.subjectCode() == null || request.subjectCode().isBlank()
                ? null
                : request.subjectCode().trim().toUpperCase(Locale.ROOT);
        Threshold threshold = new Threshold();
        threshold.setName(request.name().trim());
        threshold.setMetric(request.metric());
        threshold.setSubjectCode(subject);
        threshold.setSite(request.site() == null || request.site().isBlank() ? null : request.site().trim());
        threshold.setLimitValue(request.limitValue());
        threshold.setUnit(resolveUnit(request.metric(), subject));
        Threshold saved = repository.save(threshold);
        alertService.evaluate(YearMonth.now());
        return ThresholdDtos.Response.from(saved);
    }

    @Transactional
    public ThresholdDtos.Response deactivate(Long id) {
        Threshold threshold = repository.findById(id)
                .orElseThrow(() -> new NotFoundException("Seuil introuvable : " + id));
        threshold.setActive(false);
        return ThresholdDtos.Response.from(threshold);
    }

    private String resolveUnit(ThresholdMetric metric, String subject) {
        return switch (metric) {
            case CONSUMPTION -> {
                if (subject == null) {
                    throw new BusinessRuleException("Un seuil de consommation doit préciser le type de ressource");
                }
                ResourceType type = resourceTypeRepository.findByCode(subject)
                        .orElseThrow(() -> new NotFoundException("Type de ressource introuvable : " + subject));
                yield type.getUnit();
            }
            case WASTE -> WASTE_UNIT;
            case EMISSIONS -> {
                if (subject != null) {
                    throw new BusinessRuleException("Un seuil d'émissions porte sur le total : aucun sujet ne doit être précisé");
                }
                yield EMISSIONS_UNIT;
            }
        };
    }
}
