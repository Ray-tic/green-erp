package com.greenerp.procurement.order;

import com.greenerp.procurement.common.BusinessRuleException;
import com.greenerp.procurement.common.NotFoundException;
import com.greenerp.procurement.offer.OfferStatus;
import com.greenerp.procurement.offer.SupplierOffer;
import com.greenerp.procurement.offer.SupplierOfferRepository;
import com.greenerp.procurement.request.PurchaseRequest;
import com.greenerp.procurement.request.PurchaseRequestStatus;
import java.time.LocalDate;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class OrderService {

    private final PurchaseOrderRepository orderRepository;
    private final ReceptionRepository receptionRepository;
    private final SupplierOfferRepository offerRepository;

    public OrderService(
            PurchaseOrderRepository orderRepository,
            ReceptionRepository receptionRepository,
            SupplierOfferRepository offerRepository) {
        this.orderRepository = orderRepository;
        this.receptionRepository = receptionRepository;
        this.offerRepository = offerRepository;
    }

    @Transactional(readOnly = true)
    public List<OrderDtos.Response> list() {
        return orderRepository.findAllByOrderByIdDesc().stream().map(OrderDtos.Response::from).toList();
    }

    @Transactional(readOnly = true)
    public OrderDtos.Response get(Long id) {
        return OrderDtos.Response.from(find(id));
    }

    @Transactional
    public OrderDtos.Response create(OrderDtos.CreateRequest request, String user) {
        SupplierOffer offer = offerRepository.findByIdForUpdate(request.offerId())
                .orElseThrow(() -> new NotFoundException("Offre introuvable : " + request.offerId()));
        PurchaseRequest purchaseRequest = offer.getPurchaseRequest();
        if (offer.getStatus() != OfferStatus.SUBMITTED) {
            throw new BusinessRuleException("Cette offre n'est plus disponible");
        }
        if (purchaseRequest.getStatus() != PurchaseRequestStatus.VALIDATED) {
            throw new BusinessRuleException("La demande d'achat doit être validée avant de passer commande");
        }
        if (!offer.getSupplier().isActive()) {
            throw new BusinessRuleException("Le fournisseur « " + offer.getSupplier().getName() + " » est désactivé");
        }
        if (offer.getValidUntil() != null && offer.getValidUntil().isBefore(LocalDate.now())) {
            throw new BusinessRuleException("Cette offre a expiré le " + offer.getValidUntil());
        }

        offer.setStatus(OfferStatus.SELECTED);
        offerRepository.findByPurchaseRequestIdOrderByIdAsc(purchaseRequest.getId()).stream()
                .filter(other -> !other.getId().equals(offer.getId()))
                .forEach(other -> other.setStatus(OfferStatus.REJECTED));
        purchaseRequest.setStatus(PurchaseRequestStatus.ORDERED);

        PurchaseOrder order = new PurchaseOrder();
        order.setPurchaseRequest(purchaseRequest);
        order.setOffer(offer);
        order.setSupplier(offer.getSupplier());
        order.setProductId(purchaseRequest.getProductId());
        order.setProductReference(purchaseRequest.getProductReference());
        order.setProductName(purchaseRequest.getProductName());
        order.setUnit(purchaseRequest.getUnit());
        order.setQuantity(purchaseRequest.getRequestedQuantity());
        order.setUnitPrice(offer.getUnitPrice());
        order.setCurrency(offer.getCurrency());
        order.setCo2ePerUnitKg(offer.getCo2ePerUnitKg());
        order.setDataQuality(offer.getDataQuality());
        order.setOriginCountry(offer.getOriginCountry());
        order.setTransportMode(offer.getTransportMode());
        order.setDestinationWarehouseId(request.destinationWarehouseId());
        order.setStatus(OrderStatus.CREATED);
        order.setCreatedBy(user);
        return OrderDtos.Response.from(orderRepository.save(order));
    }

    @Transactional
    public OrderDtos.Response send(Long id) {
        return transition(id, OrderStatus.SENT);
    }

    @Transactional
    public OrderDtos.Response cancel(Long id) {
        return transition(id, OrderStatus.CANCELLED);
    }

    // Verrou sur la commande : deux réceptions simultanées ne peuvent pas dépasser la quantité commandée.
    @Transactional
    public OrderDtos.ReceptionResponse receive(Long orderId, OrderDtos.ReceptionRequest request, String user) {
        if (request.clientReference() != null) {
            var replay = receptionRepository.findByPurchaseOrderIdAndClientReference(orderId, request.clientReference());
            if (replay.isPresent()) {
                return OrderDtos.ReceptionResponse.from(replay.get());
            }
        }
        PurchaseOrder order = orderRepository.findByIdForUpdate(orderId)
                .orElseThrow(() -> new NotFoundException("Commande d'achat introuvable : " + orderId));
        if (!order.getStatus().acceptsReceptions()) {
            throw new BusinessRuleException(
                    "La commande " + orderId + " est au statut " + order.getStatus() + " : réception impossible");
        }
        var remaining = order.getQuantity().subtract(order.getReceivedQuantity());
        if (request.quantity().compareTo(remaining) > 0) {
            throw new BusinessRuleException(String.format(
                    "Quantité reçue supérieure au reste à recevoir : %s %s attendus, %s %s déclarés",
                    remaining.stripTrailingZeros().toPlainString(), order.getUnit(),
                    request.quantity().stripTrailingZeros().toPlainString(), order.getUnit()));
        }
        order.setReceivedQuantity(order.getReceivedQuantity().add(request.quantity()));
        order.setStatus(order.getReceivedQuantity().compareTo(order.getQuantity()) >= 0
                ? OrderStatus.RECEIVED
                : OrderStatus.PARTIALLY_RECEIVED);

        Reception reception = new Reception();
        reception.setPurchaseOrder(order);
        reception.setQuantity(request.quantity());
        reception.setClientReference(request.clientReference());
        reception.setNote(request.note());
        reception.setReceivedBy(user);
        return OrderDtos.ReceptionResponse.from(receptionRepository.save(reception));
    }

    @Transactional(readOnly = true)
    public List<OrderDtos.ReceptionResponse> listReceptions(Long orderId) {
        find(orderId);
        return receptionRepository.findByPurchaseOrderIdOrderByIdAsc(orderId).stream()
                .map(OrderDtos.ReceptionResponse::from)
                .toList();
    }

    private OrderDtos.Response transition(Long id, OrderStatus target) {
        PurchaseOrder order = find(id);
        if (!order.getStatus().canTransitionTo(target)) {
            throw new BusinessRuleException(
                    "Transition interdite pour la commande " + id + " : " + order.getStatus() + " → " + target);
        }
        order.setStatus(target);
        return OrderDtos.Response.from(order);
    }

    private PurchaseOrder find(Long id) {
        return orderRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Commande d'achat introuvable : " + id));
    }
}
