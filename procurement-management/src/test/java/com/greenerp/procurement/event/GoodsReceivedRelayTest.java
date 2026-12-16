package com.greenerp.procurement.event;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.greenerp.procurement.offer.DataQuality;
import com.greenerp.procurement.offer.TransportMode;
import com.greenerp.procurement.order.PurchaseOrder;
import com.greenerp.procurement.order.Reception;
import com.greenerp.procurement.order.ReceptionRepository;
import com.greenerp.procurement.supplier.Supplier;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.rabbit.core.RabbitTemplate;

@ExtendWith(MockitoExtension.class)
class GoodsReceivedRelayTest {

    @Mock
    private ReceptionRepository receptionRepository;
    @Mock
    private RabbitTemplate rabbitTemplate;

    @InjectMocks
    private GoodsReceivedRelay relay;

    @Test
    void eventCarriesTheEnvironmentalDataOfTheOrder() {
        Reception reception = reception(order(new BigDecimal("0.4000"), DataQuality.VERIFIED));
        when(receptionRepository.findTop50ByEventPublishedAtIsNullOrderByIdAsc()).thenReturn(List.of(reception));

        relay.publishPending();

        GoodsReceived event = publishedEvent();
        assertThat(event.version()).isEqualTo(2);
        assertThat(event.receptionId()).isEqualTo(7L);
        assertThat(event.quantity()).isEqualByComparingTo("5");
        assertThat(event.supplierName()).isEqualTo("EcoPack");
        assertThat(event.originCountry()).isEqualTo("Tunisie");
        assertThat(event.transportMode()).isEqualTo("ROAD");
        assertThat(event.co2ePerUnitKg()).isEqualByComparingTo("0.4");
        assertThat(event.dataQuality()).isEqualTo("VERIFIED");
        assertThat(reception.getEventPublishedAt()).isNotNull();
    }

    @Test
    void eventHasNoEnvironmentalDataWhenTheSupplierDeclaredNone() {
        Reception reception = reception(order(null, null));
        when(receptionRepository.findTop50ByEventPublishedAtIsNullOrderByIdAsc()).thenReturn(List.of(reception));

        relay.publishPending();

        GoodsReceived event = publishedEvent();
        assertThat(event.co2ePerUnitKg()).isNull();
        assertThat(event.dataQuality()).isNull();
    }

    @Test
    void receptionStaysPendingWhenTheBrokerIsUnavailable() {
        Reception reception = reception(order(null, null));
        when(receptionRepository.findTop50ByEventPublishedAtIsNullOrderByIdAsc()).thenReturn(List.of(reception));
        doThrow(new AmqpException("broker indisponible"))
                .when(rabbitTemplate).convertAndSend(anyString(), anyString(), any(Object.class));

        relay.publishPending();

        assertThat(reception.getEventPublishedAt()).isNull();
    }

    private GoodsReceived publishedEvent() {
        ArgumentCaptor<Object> captor = ArgumentCaptor.forClass(Object.class);
        verify(rabbitTemplate).convertAndSend(
                eq(RabbitMqConfig.PROCUREMENT_EXCHANGE), eq(RabbitMqConfig.GOODS_RECEIVED_ROUTING_KEY), captor.capture());
        return (GoodsReceived) captor.getValue();
    }

    private PurchaseOrder order(BigDecimal co2ePerUnitKg, DataQuality dataQuality) {
        Supplier supplier = new Supplier();
        supplier.setName("EcoPack");
        PurchaseOrder order = new PurchaseOrder();
        order.setId(3L);
        order.setSupplier(supplier);
        order.setProductId(9L);
        order.setProductReference("PAL-001");
        order.setUnit("pcs");
        order.setDestinationWarehouseId(2L);
        order.setOriginCountry("Tunisie");
        order.setTransportMode(TransportMode.ROAD);
        order.setCo2ePerUnitKg(co2ePerUnitKg);
        order.setDataQuality(dataQuality);
        return order;
    }

    private Reception reception(PurchaseOrder order) {
        Reception reception = new Reception();
        reception.setId(7L);
        reception.setEventId(UUID.randomUUID());
        reception.setQuantity(new BigDecimal("5"));
        reception.setReceivedAt(Instant.parse("2026-12-15T10:00:00Z"));
        reception.setPurchaseOrder(order);
        return reception;
    }
}
