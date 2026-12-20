package com.greenerp.procurement.provenance;

import com.greenerp.procurement.order.PurchaseOrder;
import com.greenerp.procurement.order.PurchaseOrderRepository;
import com.greenerp.procurement.order.Reception;
import com.greenerp.procurement.order.ReceptionRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

// La provenance d'un produit est reconstituée à partir des quantités réellement reçues, jamais des quantités
// commandées : une commande non reçue n'a encore aucune provenance.
@Service
public class ProvenanceService {

    private final PurchaseOrderRepository orderRepository;
    private final ReceptionRepository receptionRepository;

    public ProvenanceService(PurchaseOrderRepository orderRepository, ReceptionRepository receptionRepository) {
        this.orderRepository = orderRepository;
        this.receptionRepository = receptionRepository;
    }

    @Transactional(readOnly = true)
    public ProvenanceDtos.Provenance provenance(Long productId) {
        List<PurchaseOrder> orders =
                orderRepository.findByProductIdAndReceivedQuantityGreaterThanOrderByIdDesc(productId, BigDecimal.ZERO);

        List<ProvenanceDtos.Line> lines = new ArrayList<>();
        Map<String, BigDecimal> quantityByOrigin = new LinkedHashMap<>();
        BigDecimal total = BigDecimal.ZERO;
        for (PurchaseOrder order : orders) {
            List<Reception> receptions = receptionRepository.findByPurchaseOrderIdOrderByIdAsc(order.getId());
            List<String> lots = receptions.stream()
                    .map(Reception::getLotReference)
                    .filter(lot -> lot != null)
                    .distinct()
                    .toList();
            lines.add(new ProvenanceDtos.Line(
                    order.getId(),
                    order.getSupplier().getName(),
                    order.getOriginCountry(),
                    order.getTransportMode(),
                    order.getCo2ePerUnitKg(),
                    order.getDataQuality(),
                    order.getReceivedQuantity(),
                    order.getUnit(),
                    receptions.isEmpty() ? null : receptions.get(receptions.size() - 1).getReceivedAt(),
                    lots));
            quantityByOrigin.merge(order.getOriginCountry(), order.getReceivedQuantity(), BigDecimal::add);
            total = total.add(order.getReceivedQuantity());
        }

        BigDecimal grandTotal = total;
        List<ProvenanceDtos.OriginShare> byOrigin = quantityByOrigin.entrySet().stream()
                .map(entry -> new ProvenanceDtos.OriginShare(
                        entry.getKey(),
                        entry.getValue(),
                        entry.getValue().multiply(BigDecimal.valueOf(100)).divide(grandTotal, 1, RoundingMode.HALF_UP)))
                .sorted(Comparator.comparing(ProvenanceDtos.OriginShare::quantity).reversed())
                .toList();
        PurchaseOrder latest = orders.isEmpty() ? null : orders.get(0);
        return new ProvenanceDtos.Provenance(
                productId,
                latest == null ? null : latest.getProductReference(),
                latest == null ? null : latest.getUnit(),
                total,
                byOrigin,
                lines);
    }
}
