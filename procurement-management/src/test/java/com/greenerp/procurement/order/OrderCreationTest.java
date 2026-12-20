package com.greenerp.procurement.order;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.greenerp.procurement.offer.DataQuality;
import com.greenerp.procurement.offer.OfferStatus;
import com.greenerp.procurement.offer.SupplierOffer;
import com.greenerp.procurement.offer.SupplierOfferRepository;
import com.greenerp.procurement.offer.TransportMode;
import com.greenerp.procurement.request.PurchaseRequest;
import com.greenerp.procurement.request.PurchaseRequestStatus;
import com.greenerp.procurement.supplier.Supplier;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class OrderCreationTest {

    @Mock
    private PurchaseOrderRepository orderRepository;
    @Mock
    private ReceptionRepository receptionRepository;
    @Mock
    private SupplierOfferRepository offerRepository;
    @Mock
    private com.greenerp.procurement.delivery.DeliveryRepository deliveryRepository;

    @InjectMocks
    private OrderService orderService;

    @Test
    void orderCopiesTheEnvironmentalDataOfTheSelectedOffer() {
        PurchaseRequest request = validatedRequest();
        SupplierOffer selected = offer(5L, request, "0.4000", DataQuality.VERIFIED);
        SupplierOffer other = offer(6L, request, "1.9000", DataQuality.ESTIMATED);
        givenOffers(request, selected, other);

        OrderDtos.Response response = orderService.create(new OrderDtos.CreateRequest(5L, 3L), "tester");

        ArgumentCaptor<PurchaseOrder> captor = ArgumentCaptor.forClass(PurchaseOrder.class);
        verify(orderRepository).save(captor.capture());
        assertThat(captor.getValue().getCo2ePerUnitKg()).isEqualByComparingTo("0.4");
        assertThat(captor.getValue().getDataQuality()).isEqualTo(DataQuality.VERIFIED);
        assertThat(captor.getValue().getOriginCountry()).isEqualTo("Tunisie");
        assertThat(captor.getValue().getTransportMode()).isEqualTo(TransportMode.ROAD);
        assertThat(response.dataQuality()).isEqualTo(DataQuality.VERIFIED);
        assertThat(selected.getStatus()).isEqualTo(OfferStatus.SELECTED);
        assertThat(other.getStatus()).isEqualTo(OfferStatus.REJECTED);
        assertThat(request.getStatus()).isEqualTo(PurchaseRequestStatus.ORDERED);
    }

    @Test
    void orderKeepsMissingEnvironmentalDataMissing() {
        PurchaseRequest request = validatedRequest();
        SupplierOffer selected = offer(5L, request, null, null);
        givenOffers(request, selected);

        orderService.create(new OrderDtos.CreateRequest(5L, 3L), "tester");

        ArgumentCaptor<PurchaseOrder> captor = ArgumentCaptor.forClass(PurchaseOrder.class);
        verify(orderRepository).save(captor.capture());
        assertThat(captor.getValue().getCo2ePerUnitKg()).isNull();
        assertThat(captor.getValue().getDataQuality()).isNull();
    }

    private void givenOffers(PurchaseRequest request, SupplierOffer selected, SupplierOffer... others) {
        when(offerRepository.findByIdForUpdate(selected.getId())).thenReturn(Optional.of(selected));
        when(offerRepository.findByPurchaseRequestIdOrderByIdAsc(request.getId()))
                .thenReturn(java.util.stream.Stream.concat(
                        java.util.stream.Stream.of(selected), java.util.stream.Stream.of(others)).toList());
        when(orderRepository.save(any(PurchaseOrder.class))).thenAnswer(call -> call.getArgument(0));
    }

    private PurchaseRequest validatedRequest() {
        PurchaseRequest request = new PurchaseRequest();
        request.setId(1L);
        request.setProductId(9L);
        request.setProductReference("PAL-001");
        request.setProductName("Palette");
        request.setUnit("pcs");
        request.setRequestedQuantity(new BigDecimal("13"));
        request.setStatus(PurchaseRequestStatus.VALIDATED);
        return request;
    }

    private SupplierOffer offer(Long id, PurchaseRequest request, String co2ePerUnitKg, DataQuality dataQuality) {
        Supplier supplier = new Supplier();
        supplier.setId(id);
        supplier.setName("Fournisseur " + id);
        supplier.setActive(true);
        SupplierOffer offer = new SupplierOffer();
        offer.setId(id);
        offer.setPurchaseRequest(request);
        offer.setSupplier(supplier);
        offer.setUnitPrice(new BigDecimal("2.10"));
        offer.setCurrency("EUR");
        offer.setLeadTimeDays(7);
        offer.setOriginCountry("Tunisie");
        offer.setTransportMode(TransportMode.ROAD);
        offer.setCo2ePerUnitKg(co2ePerUnitKg == null ? null : new BigDecimal(co2ePerUnitKg));
        offer.setDataQuality(dataQuality);
        offer.setStatus(OfferStatus.SUBMITTED);
        return offer;
    }
}
