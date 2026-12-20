package com.greenerp.procurement.provenance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import com.greenerp.procurement.offer.DataQuality;
import com.greenerp.procurement.offer.TransportMode;
import com.greenerp.procurement.order.PurchaseOrder;
import com.greenerp.procurement.order.PurchaseOrderRepository;
import com.greenerp.procurement.order.Reception;
import com.greenerp.procurement.order.ReceptionRepository;
import com.greenerp.procurement.supplier.Supplier;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class ProvenanceServiceTest {

    @Mock
    private PurchaseOrderRepository orderRepository;
    @Mock
    private ReceptionRepository receptionRepository;

    @InjectMocks
    private ProvenanceService service;

    @Test
    void provenanceGroupsReceivedQuantitiesByOriginCountry() {
        PurchaseOrder tunisia = order(2L, "Tunisie", "10");
        PurchaseOrder morocco = order(1L, "Maroc", "5");
        when(orderRepository.findByProductIdAndReceivedQuantityGreaterThanOrderByIdDesc(9L, BigDecimal.ZERO))
                .thenReturn(List.of(tunisia, morocco));
        when(receptionRepository.findByPurchaseOrderIdOrderByIdAsc(2L))
                .thenReturn(List.of(reception(tunisia, "LOT-A"), reception(tunisia, "LOT-A"), reception(tunisia, null)));
        when(receptionRepository.findByPurchaseOrderIdOrderByIdAsc(1L)).thenReturn(List.of(reception(morocco, "LOT-B")));

        ProvenanceDtos.Provenance provenance = service.provenance(9L);

        assertThat(provenance.productReference()).isEqualTo("PAL-001");
        assertThat(provenance.totalReceived()).isEqualByComparingTo("15");
        assertThat(provenance.byOrigin()).extracting(ProvenanceDtos.OriginShare::originCountry).containsExactly("Tunisie", "Maroc");
        assertThat(provenance.byOrigin().get(0).sharePercent()).isEqualByComparingTo("66.7");
        assertThat(provenance.byOrigin().get(1).sharePercent()).isEqualByComparingTo("33.3");
        assertThat(provenance.lines().get(0).lotReferences()).containsExactly("LOT-A");
        assertThat(provenance.lines().get(1).dataQuality()).isEqualTo(DataQuality.ESTIMATED);
    }

    @Test
    void productWithoutAnyReceptionHasNoOriginAndNoReference() {
        when(orderRepository.findByProductIdAndReceivedQuantityGreaterThanOrderByIdDesc(9L, BigDecimal.ZERO))
                .thenReturn(List.of());

        ProvenanceDtos.Provenance provenance = service.provenance(9L);

        assertThat(provenance.productReference()).isNull();
        assertThat(provenance.byOrigin()).isEmpty();
        assertThat(provenance.lines()).isEmpty();
        assertThat(provenance.totalReceived()).isEqualByComparingTo("0");
    }

    private static PurchaseOrder order(Long id, String origin, String received) {
        Supplier supplier = new Supplier();
        supplier.setId(id);
        supplier.setName("Fournisseur " + id);
        PurchaseOrder order = new PurchaseOrder();
        order.setId(id);
        order.setSupplier(supplier);
        order.setProductId(9L);
        order.setProductReference("PAL-001");
        order.setUnit("pcs");
        order.setOriginCountry(origin);
        order.setTransportMode(TransportMode.ROAD);
        order.setCo2ePerUnitKg(new BigDecimal("0.5"));
        order.setDataQuality(DataQuality.ESTIMATED);
        order.setReceivedQuantity(new BigDecimal(received));
        return order;
    }

    private static Reception reception(PurchaseOrder order, String lot) {
        Reception reception = new Reception();
        reception.setPurchaseOrder(order);
        reception.setLotReference(lot);
        reception.setReceivedAt(Instant.parse("2026-12-10T10:00:00Z"));
        return reception;
    }
}
