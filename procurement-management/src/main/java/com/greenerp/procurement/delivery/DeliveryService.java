package com.greenerp.procurement.delivery;

import com.greenerp.procurement.common.BusinessRuleException;
import com.greenerp.procurement.common.NotFoundException;
import com.greenerp.procurement.order.PurchaseOrder;
import com.greenerp.procurement.order.PurchaseOrderRepository;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DeliveryService {

    private final DeliveryRepository deliveryRepository;
    private final PurchaseOrderRepository orderRepository;

    public DeliveryService(DeliveryRepository deliveryRepository, PurchaseOrderRepository orderRepository) {
        this.deliveryRepository = deliveryRepository;
        this.orderRepository = orderRepository;
    }

    @Transactional(readOnly = true)
    public List<DeliveryDtos.Response> list(DeliveryStatus status) {
        List<Delivery> deliveries =
                status == null ? deliveryRepository.findAllByOrderByIdDesc() : deliveryRepository.findByStatusOrderByIdDesc(status);
        return deliveries.stream().map(DeliveryDtos.Response::from).toList();
    }

    @Transactional(readOnly = true)
    public List<DeliveryDtos.Response> listForOrder(Long orderId) {
        if (!orderRepository.existsById(orderId)) {
            throw new NotFoundException("Commande d'achat introuvable : " + orderId);
        }
        return deliveryRepository.findByPurchaseOrderIdOrderByIdAsc(orderId).stream()
                .map(DeliveryDtos.Response::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public DeliveryDtos.Response get(Long id) {
        return DeliveryDtos.Response.from(find(id));
    }

    // Le verrou sur la commande sérialise les annonces : la somme des livraisons actives ne dépasse jamais le reste à recevoir.
    @Transactional
    public DeliveryDtos.Response create(Long orderId, DeliveryDtos.CreateRequest request, String user) {
        PurchaseOrder order = orderRepository.findByIdForUpdate(orderId)
                .orElseThrow(() -> new NotFoundException("Commande d'achat introuvable : " + orderId));
        if (!order.getStatus().acceptsReceptions()) {
            throw new BusinessRuleException(
                    "La commande " + orderId + " est au statut " + order.getStatus() + " : livraison impossible à planifier");
        }
        var expectedOn = request.expectedOn() != null ? request.expectedOn() : order.getExpectedDeliveryOn();
        if (expectedOn == null) {
            throw new BusinessRuleException("Indiquez la date de livraison prévue : la commande n'en a pas");
        }
        BigDecimal alreadyAnnounced = deliveryRepository
                .findByPurchaseOrderIdAndStatusIn(orderId, DeliveryStatus.ACTIVE).stream()
                .map(Delivery::getQuantity)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal unannounced = order.getQuantity().subtract(order.getReceivedQuantity()).subtract(alreadyAnnounced);
        if (request.quantity().compareTo(unannounced) > 0) {
            throw new BusinessRuleException(String.format(
                    "Quantité supérieure au reste à livrer non planifié : %s %s possibles, %s %s annoncés",
                    unannounced.stripTrailingZeros().toPlainString(), order.getUnit(),
                    request.quantity().stripTrailingZeros().toPlainString(), order.getUnit()));
        }

        Delivery delivery = new Delivery();
        delivery.setPurchaseOrder(order);
        delivery.setQuantity(request.quantity());
        delivery.setExpectedOn(expectedOn);
        delivery.setCarrier(blankToNull(request.carrier()));
        delivery.setTrackingReference(blankToNull(request.trackingReference()));
        delivery.setCreatedBy(user);
        return DeliveryDtos.Response.from(deliveryRepository.save(delivery));
    }

    // Rejouer l'expédition d'une livraison déjà en transit la renvoie telle quelle.
    @Transactional
    public DeliveryDtos.Response ship(Long id) {
        Delivery delivery = lock(id);
        if (delivery.getStatus() == DeliveryStatus.IN_TRANSIT) {
            return DeliveryDtos.Response.from(delivery);
        }
        requireTransition(delivery, DeliveryStatus.IN_TRANSIT);
        delivery.setStatus(DeliveryStatus.IN_TRANSIT);
        delivery.setShippedAt(now());
        return DeliveryDtos.Response.from(delivery);
    }

    @Transactional
    public DeliveryDtos.Response reschedule(Long id, DeliveryDtos.RescheduleRequest request) {
        Delivery delivery = lock(id);
        if (!delivery.getStatus().isActive()) {
            throw new BusinessRuleException("La livraison " + id + " est au statut " + delivery.getStatus()
                    + " : sa date prévue ne peut plus être modifiée");
        }
        delivery.setExpectedOn(request.expectedOn());
        return DeliveryDtos.Response.from(delivery);
    }

    @Transactional
    public DeliveryDtos.Response cancel(Long id) {
        Delivery delivery = lock(id);
        requireTransition(delivery, DeliveryStatus.CANCELLED);
        delivery.setStatus(DeliveryStatus.CANCELLED);
        return DeliveryDtos.Response.from(delivery);
    }

    private Delivery find(Long id) {
        return deliveryRepository.findById(id).orElseThrow(() -> new NotFoundException("Livraison introuvable : " + id));
    }

    private Delivery lock(Long id) {
        return deliveryRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new NotFoundException("Livraison introuvable : " + id));
    }

    private static void requireTransition(Delivery delivery, DeliveryStatus next) {
        if (!delivery.getStatus().canTransitionTo(next)) {
            throw new BusinessRuleException("Transition interdite pour la livraison " + delivery.getId() + " : "
                    + delivery.getStatus() + " → " + next);
        }
    }

    // PostgreSQL conserve les microsecondes : la réponse initiale et un rejeu affichent ainsi la même date.
    private static Instant now() {
        return Instant.now().truncatedTo(ChronoUnit.MICROS);
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
