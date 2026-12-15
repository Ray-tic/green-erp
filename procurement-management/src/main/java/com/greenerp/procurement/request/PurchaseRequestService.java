package com.greenerp.procurement.request;

import com.greenerp.procurement.common.BusinessRuleException;
import com.greenerp.procurement.common.NotFoundException;
import com.greenerp.procurement.event.LowStockDetectedMessage;
import jakarta.persistence.criteria.Predicate;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PurchaseRequestService {

    private static final Logger log = LoggerFactory.getLogger(PurchaseRequestService.class);
    private static final int SUPPORTED_EVENT_VERSION = 1;
    private static final String EVENT_AUTHOR = "event:LowStockDetected";

    private final PurchaseRequestRepository repository;
    private final int restockMultiplier;
    private final boolean autoValidate;

    public PurchaseRequestService(
            PurchaseRequestRepository repository,
            @Value("${procurement.purchase-request.restock-multiplier:2}") int restockMultiplier,
            @Value("${procurement.purchase-request.auto-validate:false}") boolean autoValidate) {
        this.repository = repository;
        this.restockMultiplier = restockMultiplier;
        this.autoValidate = autoValidate;
    }

    // Idempotent : un événement redélivré par RabbitMQ ne crée jamais une seconde demande.
    @Transactional
    public void createFromLowStock(LowStockDetectedMessage event) {
        if (event.version() != SUPPORTED_EVENT_VERSION) {
            throw new IllegalStateException("Version de LowStockDetected non supportée : " + event.version());
        }
        if (repository.existsBySourceEventId(event.eventId())) {
            log.info("LowStockDetected {} déjà traité, ignoré", event.eventId());
            return;
        }
        BigDecimal targetStock = event.minimumThreshold().multiply(BigDecimal.valueOf(restockMultiplier));
        BigDecimal quantity = targetStock.subtract(event.currentQuantity());
        if (quantity.signum() <= 0) {
            log.warn("LowStockDetected {} ignoré : aucune quantité à commander", event.eventId());
            return;
        }
        PurchaseRequest request = new PurchaseRequest();
        request.setProductId(event.productId());
        request.setProductReference(event.productReference());
        request.setProductName(event.productName());
        request.setUnit(event.unit());
        request.setRequestedQuantity(quantity);
        request.setStatus(autoValidate ? PurchaseRequestStatus.VALIDATED : PurchaseRequestStatus.PENDING_VALIDATION);
        request.setSourceEventId(event.eventId());
        request.setReason("Stock sous le seuil minimal (" + event.minimumThreshold().stripTrailingZeros().toPlainString()
                + " " + event.unit() + ")");
        request.setCreatedBy(EVENT_AUTHOR);
        repository.save(request);
        log.info("Demande d'achat créée pour {} : {} {} (événement {})",
                event.productReference(), quantity.stripTrailingZeros().toPlainString(), event.unit(), event.eventId());
    }

    @Transactional(readOnly = true)
    public List<PurchaseRequestDtos.Response> list(PurchaseRequestStatus status, Long productId) {
        Specification<PurchaseRequest> filter = (root, query, builder) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (status != null) {
                predicates.add(builder.equal(root.get("status"), status));
            }
            if (productId != null) {
                predicates.add(builder.equal(root.get("productId"), productId));
            }
            return builder.and(predicates.toArray(Predicate[]::new));
        };
        return repository.findAll(filter, Sort.by(Sort.Direction.DESC, "id")).stream()
                .map(PurchaseRequestDtos.Response::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public PurchaseRequestDtos.Response get(Long id) {
        return PurchaseRequestDtos.Response.from(find(id));
    }

    @Transactional
    public PurchaseRequestDtos.Response create(PurchaseRequestDtos.CreateRequest request, String user) {
        PurchaseRequest entity = new PurchaseRequest();
        entity.setProductId(request.productId());
        entity.setProductReference(request.productReference().trim());
        entity.setProductName(request.productName().trim());
        entity.setUnit(request.unit().trim());
        entity.setRequestedQuantity(request.quantity());
        entity.setStatus(autoValidate ? PurchaseRequestStatus.VALIDATED : PurchaseRequestStatus.PENDING_VALIDATION);
        entity.setReason(request.reason());
        entity.setCreatedBy(user);
        return PurchaseRequestDtos.Response.from(repository.save(entity));
    }

    @Transactional
    public PurchaseRequestDtos.Response validate(Long id) {
        return transition(id, PurchaseRequestStatus.VALIDATED);
    }

    @Transactional
    public PurchaseRequestDtos.Response cancel(Long id) {
        return transition(id, PurchaseRequestStatus.CANCELLED);
    }

    private PurchaseRequestDtos.Response transition(Long id, PurchaseRequestStatus target) {
        PurchaseRequest request = find(id);
        if (!request.getStatus().canTransitionTo(target)) {
            throw new BusinessRuleException(
                    "Transition interdite pour la demande d'achat " + id + " : " + request.getStatus() + " → " + target);
        }
        request.setStatus(target);
        return PurchaseRequestDtos.Response.from(request);
    }

    private PurchaseRequest find(Long id) {
        return repository.findById(id).orElseThrow(() -> new NotFoundException("Demande d'achat introuvable : " + id));
    }
}
