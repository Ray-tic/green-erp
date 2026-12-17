package com.greenerp.sustainability.emission;

import com.greenerp.sustainability.common.BusinessRuleException;
import com.greenerp.sustainability.common.ConflictException;
import com.greenerp.sustainability.common.NotFoundException;
import com.greenerp.sustainability.resource.ResourceType;
import com.greenerp.sustainability.resource.ResourceTypeRepository;
import java.util.List;
import java.util.Locale;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class EmissionFactorService {

    private static final String WASTE_UNIT = "kg";

    private final EmissionFactorRepository repository;
    private final ResourceTypeRepository resourceTypeRepository;

    public EmissionFactorService(EmissionFactorRepository repository, ResourceTypeRepository resourceTypeRepository) {
        this.repository = repository;
        this.resourceTypeRepository = resourceTypeRepository;
    }

    @Transactional(readOnly = true)
    public List<EmissionFactorDtos.Response> list(ActivityType activityType, String subjectCode) {
        String subject = subjectCode == null ? null : subjectCode.trim().toUpperCase(Locale.ROOT);
        return repository.findAllByOrderByActivityTypeAscSubjectCodeAscValidFromDesc().stream()
                .filter(factor -> activityType == null || factor.getActivityType() == activityType)
                .filter(factor -> subject == null || factor.getSubjectCode().equals(subject))
                .map(EmissionFactorDtos.Response::from)
                .toList();
    }

    @Transactional
    public EmissionFactorDtos.Response create(EmissionFactorDtos.CreateRequest request) {
        String subject = request.subjectCode().trim().toUpperCase(Locale.ROOT);
        String unit = request.unit().trim();
        if (request.validTo() != null && request.validTo().isBefore(request.validFrom())) {
            throw new BusinessRuleException("La fin de validité doit être postérieure ou égale au début");
        }
        requireConsistentUnit(request.activityType(), subject, unit);
        if (repository.existsByActivityTypeAndSubjectCodeAndValidFrom(request.activityType(), subject, request.validFrom())) {
            throw new ConflictException("Un facteur existe déjà pour " + subject + " à partir du " + request.validFrom());
        }
        EmissionFactor factor = new EmissionFactor();
        factor.setActivityType(request.activityType());
        factor.setSubjectCode(subject);
        factor.setValueKgCo2ePerUnit(request.valueKgCo2ePerUnit());
        factor.setUnit(unit);
        factor.setSource(request.source().trim());
        factor.setValidFrom(request.validFrom());
        factor.setValidTo(request.validTo());
        factor.setNotes(request.notes());
        factor.setDemoData(false);
        return EmissionFactorDtos.Response.from(repository.save(factor));
    }

    // Les calculs déjà réalisés gardent une copie du facteur utilisé : modifier un facteur ne les change pas.
    @Transactional
    public EmissionFactorDtos.Response update(Long id, EmissionFactorDtos.UpdateRequest request) {
        EmissionFactor factor = repository.findById(id)
                .orElseThrow(() -> new NotFoundException("Facteur d'émission introuvable : " + id));
        if (request.validTo() != null && request.validTo().isBefore(factor.getValidFrom())) {
            throw new BusinessRuleException("La fin de validité doit être postérieure ou égale au début");
        }
        factor.setValueKgCo2ePerUnit(request.valueKgCo2ePerUnit());
        factor.setSource(request.source().trim());
        factor.setValidTo(request.validTo());
        factor.setNotes(request.notes());
        factor.setDemoData(false);
        return EmissionFactorDtos.Response.from(factor);
    }

    private void requireConsistentUnit(ActivityType activityType, String subject, String unit) {
        if (activityType == ActivityType.WASTE) {
            if (!WASTE_UNIT.equals(unit)) {
                throw new BusinessRuleException("Un facteur de déchet doit être exprimé par " + WASTE_UNIT);
            }
            return;
        }
        ResourceType type = resourceTypeRepository.findByCode(subject)
                .orElseThrow(() -> new NotFoundException("Type de ressource introuvable : " + subject));
        if (!type.getUnit().equals(unit)) {
            throw new BusinessRuleException(
                    "L'unité du facteur (" + unit + ") doit correspondre à celle de la ressource (" + type.getUnit() + ")");
        }
    }
}
