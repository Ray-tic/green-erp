package com.greenerp.procurement.offer;

import com.greenerp.procurement.common.BusinessRuleException;
import com.greenerp.procurement.common.ConflictException;
import com.greenerp.procurement.common.NotFoundException;
import com.greenerp.procurement.request.PurchaseRequest;
import com.greenerp.procurement.request.PurchaseRequestRepository;
import com.greenerp.procurement.request.PurchaseRequestStatus;
import com.greenerp.procurement.supplier.Supplier;
import com.greenerp.procurement.supplier.SupplierRepository;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class OfferService {

    private final SupplierOfferRepository offerRepository;
    private final PurchaseRequestRepository requestRepository;
    private final SupplierRepository supplierRepository;
    private final OfferComparator comparator;

    public OfferService(
            SupplierOfferRepository offerRepository,
            PurchaseRequestRepository requestRepository,
            SupplierRepository supplierRepository,
            OfferComparator comparator) {
        this.offerRepository = offerRepository;
        this.requestRepository = requestRepository;
        this.supplierRepository = supplierRepository;
        this.comparator = comparator;
    }

    @Transactional
    public OfferDtos.Response create(Long requestId, OfferDtos.Request request) {
        PurchaseRequest purchaseRequest = findRequest(requestId);
        if (purchaseRequest.getStatus() != PurchaseRequestStatus.VALIDATED) {
            throw new BusinessRuleException("Les offres ne peuvent être enregistrées que pour une demande d'achat validée");
        }
        Supplier supplier = supplierRepository.findById(request.supplierId())
                .orElseThrow(() -> new NotFoundException("Fournisseur introuvable : " + request.supplierId()));
        if (!supplier.isActive()) {
            throw new BusinessRuleException("Le fournisseur « " + supplier.getName() + " » est désactivé");
        }
        if (offerRepository.existsByPurchaseRequestIdAndSupplierId(requestId, supplier.getId())) {
            throw new ConflictException("Ce fournisseur a déjà remis une offre pour cette demande d'achat");
        }
        if ((request.co2ePerUnitKg() == null) != (request.dataQuality() == null)) {
            throw new BusinessRuleException(
                    "Les émissions de CO₂e et leur niveau de fiabilité (déclaré, estimé ou vérifié) doivent être renseignés ensemble");
        }
        SupplierOffer offer = new SupplierOffer();
        offer.setPurchaseRequest(purchaseRequest);
        offer.setSupplier(supplier);
        offer.setUnitPrice(request.unitPrice());
        offer.setCurrency(request.currency());
        offer.setLeadTimeDays(request.leadTimeDays());
        offer.setOriginCountry(request.originCountry().trim());
        offer.setTransportMode(request.transportMode());
        offer.setCo2ePerUnitKg(request.co2ePerUnitKg());
        offer.setDataQuality(request.dataQuality());
        offer.setValidUntil(request.validUntil());
        offer.setStatus(OfferStatus.SUBMITTED);
        return OfferDtos.Response.from(offerRepository.save(offer));
    }

    @Transactional(readOnly = true)
    public List<OfferDtos.Response> list(Long requestId) {
        findRequest(requestId);
        return offerRepository.findByPurchaseRequestIdOrderByIdAsc(requestId).stream()
                .map(OfferDtos.Response::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public OfferDtos.Comparison compare(Long requestId, double priceWeight, double leadTimeWeight, double environmentWeight) {
        PurchaseRequest purchaseRequest = findRequest(requestId);
        if (priceWeight < 0 || leadTimeWeight < 0 || environmentWeight < 0
                || priceWeight + leadTimeWeight + environmentWeight <= 0) {
            throw new BusinessRuleException("Les pondérations doivent être positives et leur somme strictement positive");
        }
        OfferDtos.Weights weights = new OfferDtos.Weights(priceWeight, leadTimeWeight, environmentWeight);
        List<SupplierOffer> candidates = offerRepository.findByPurchaseRequestIdOrderByIdAsc(requestId).stream()
                .filter(offer -> offer.getStatus() != OfferStatus.REJECTED)
                .toList();
        return new OfferDtos.Comparison(
                requestId,
                purchaseRequest.getRequestedQuantity(),
                weights,
                comparator.compare(candidates, purchaseRequest.getRequestedQuantity(), weights));
    }

    private PurchaseRequest findRequest(Long id) {
        return requestRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Demande d'achat introuvable : " + id));
    }
}
