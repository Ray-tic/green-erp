package com.greenerp.procurement.evaluation;

import com.greenerp.procurement.common.BusinessRuleException;
import com.greenerp.procurement.common.ConflictException;
import com.greenerp.procurement.common.NotFoundException;
import com.greenerp.procurement.order.OrderStatus;
import com.greenerp.procurement.order.PurchaseOrder;
import com.greenerp.procurement.order.PurchaseOrderRepository;
import com.greenerp.procurement.order.Reception;
import com.greenerp.procurement.order.ReceptionRepository;
import com.greenerp.procurement.supplier.Supplier;
import com.greenerp.procurement.supplier.SupplierRepository;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SupplierEvaluationService {

    private final SupplierRepository supplierRepository;
    private final PurchaseOrderRepository orderRepository;
    private final ReceptionRepository receptionRepository;
    private final SupplierRatingRepository ratingRepository;
    private final SupplierScorer scorer;

    public SupplierEvaluationService(
            SupplierRepository supplierRepository,
            PurchaseOrderRepository orderRepository,
            ReceptionRepository receptionRepository,
            SupplierRatingRepository ratingRepository,
            SupplierScorer scorer) {
        this.supplierRepository = supplierRepository;
        this.orderRepository = orderRepository;
        this.receptionRepository = receptionRepository;
        this.ratingRepository = ratingRepository;
        this.scorer = scorer;
    }

    @Transactional(readOnly = true)
    public EvaluationDtos.Evaluation evaluate(Long supplierId) {
        return evaluate(findSupplier(supplierId));
    }

    @Transactional(readOnly = true)
    public List<EvaluationDtos.Evaluation> evaluateAll() {
        return supplierRepository.findAllByOrderByNameAsc().stream().map(this::evaluate).toList();
    }

    @Transactional(readOnly = true)
    public List<EvaluationDtos.RatingResponse> listRatings(Long supplierId) {
        findSupplier(supplierId);
        return ratingRepository.findBySupplierIdOrderByIdDesc(supplierId).stream()
                .map(EvaluationDtos.RatingResponse::from)
                .toList();
    }

    @Transactional
    public EvaluationDtos.RatingResponse addRating(Long supplierId, EvaluationDtos.RatingRequest request, String user) {
        Supplier supplier = findSupplier(supplierId);
        PurchaseOrder order = null;
        if (request.purchaseOrderId() != null) {
            order = orderRepository.findById(request.purchaseOrderId())
                    .orElseThrow(() -> new NotFoundException("Commande d'achat introuvable : " + request.purchaseOrderId()));
            if (!order.getSupplier().getId().equals(supplierId)) {
                throw new BusinessRuleException(
                        "La commande " + order.getId() + " n'a pas été passée auprès de ce fournisseur");
            }
            if (order.getStatus() != OrderStatus.RECEIVED && order.getStatus() != OrderStatus.PARTIALLY_RECEIVED) {
                throw new BusinessRuleException(
                        "Une commande ne peut être notée qu'après une réception : statut " + order.getStatus());
            }
            if (ratingRepository.existsByPurchaseOrderId(order.getId())) {
                throw new ConflictException("La commande " + order.getId() + " a déjà été notée");
            }
        }
        SupplierRating rating = new SupplierRating();
        rating.setSupplier(supplier);
        rating.setPurchaseOrder(order);
        rating.setRating(request.rating());
        rating.setComment(request.comment() == null || request.comment().isBlank() ? null : request.comment().trim());
        rating.setRatedBy(user);
        return EvaluationDtos.RatingResponse.from(ratingRepository.save(rating));
    }

    private EvaluationDtos.Evaluation evaluate(Supplier supplier) {
        List<PurchaseOrder> orders = orderRepository.findBySupplierIdOrderByIdDesc(supplier.getId());
        Map<Long, Instant> lastReceptionByOrder = new HashMap<>();
        for (PurchaseOrder order : orders) {
            if (order.getStatus() == OrderStatus.RECEIVED) {
                List<Reception> receptions = receptionRepository.findByPurchaseOrderIdOrderByIdAsc(order.getId());
                if (!receptions.isEmpty()) {
                    lastReceptionByOrder.put(order.getId(), receptions.get(receptions.size() - 1).getReceivedAt());
                }
            }
        }
        return scorer.score(
                supplier, orders, lastReceptionByOrder,
                ratingRepository.findBySupplierIdOrderByIdDesc(supplier.getId()), LocalDate.now(ZoneOffset.UTC));
    }

    private Supplier findSupplier(Long id) {
        return supplierRepository.findById(id).orElseThrow(() -> new NotFoundException("Fournisseur introuvable : " + id));
    }
}
