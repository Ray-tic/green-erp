package com.greenerp.procurement.delivery;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.greenerp.procurement.common.BusinessRuleException;
import com.greenerp.procurement.order.OrderStatus;
import com.greenerp.procurement.order.PurchaseOrder;
import com.greenerp.procurement.order.PurchaseOrderRepository;
import com.greenerp.procurement.supplier.Supplier;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class DeliveryServiceTest {

    private static final LocalDate PROMISED = LocalDate.of(2026, 12, 30);

    @Mock
    private DeliveryRepository deliveryRepository;
    @Mock
    private PurchaseOrderRepository orderRepository;

    @InjectMocks
    private DeliveryService service;

    @Test
    void plannedDeliveryDefaultsToTheDateAnnouncedOnTheOrder() {
        when(orderRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(order(OrderStatus.SENT, PROMISED)));
        when(deliveryRepository.findByPurchaseOrderIdAndStatusIn(eq(1L), any())).thenReturn(List.of());
        when(deliveryRepository.save(any(Delivery.class))).thenAnswer(call -> call.getArgument(0));

        DeliveryDtos.Response response =
                service.create(1L, new DeliveryDtos.CreateRequest(new BigDecimal("5"), null, " DHL ", ""), "tester");

        assertThat(response.status()).isEqualTo(DeliveryStatus.PLANNED);
        assertThat(response.expectedOn()).isEqualTo(PROMISED);
        assertThat(response.carrier()).isEqualTo("DHL");
        assertThat(response.trackingReference()).isNull();
        assertThat(response.supplierName()).isEqualTo("Fournisseur test");
    }

    @Test
    void announcedQuantityCannotExceedTheUnplannedRemainder() {
        when(orderRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(order(OrderStatus.SENT, PROMISED)));
        Delivery existing = delivery(DeliveryStatus.PLANNED, PROMISED);
        existing.setQuantity(new BigDecimal("10"));
        when(deliveryRepository.findByPurchaseOrderIdAndStatusIn(eq(1L), any())).thenReturn(List.of(existing));

        assertThatThrownBy(() -> service.create(1L, new DeliveryDtos.CreateRequest(new BigDecimal("5"), null, null, null), "tester"))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("non planifié");
        verify(deliveryRepository, never()).save(any(Delivery.class));
    }

    @Test
    void deliveryCannotBePlannedBeforeTheOrderIsSent() {
        when(orderRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(order(OrderStatus.CREATED, null)));

        assertThatThrownBy(() -> service.create(1L, new DeliveryDtos.CreateRequest(new BigDecimal("5"), PROMISED, null, null), "tester"))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("impossible à planifier");
    }

    @Test
    void expectedDateIsRequiredWhenTheOrderHasNone() {
        when(orderRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(order(OrderStatus.SENT, null)));

        assertThatThrownBy(() -> service.create(1L, new DeliveryDtos.CreateRequest(new BigDecimal("5"), null, null, null), "tester"))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("date de livraison prévue");
    }

    @Test
    void shippingMovesToInTransitAndReplayKeepsTheShippingDate() {
        Delivery delivery = delivery(DeliveryStatus.PLANNED, PROMISED);
        when(deliveryRepository.findByIdForUpdate(4L)).thenReturn(Optional.of(delivery));

        DeliveryDtos.Response shipped = service.ship(4L);
        DeliveryDtos.Response replay = service.ship(4L);

        assertThat(shipped.status()).isEqualTo(DeliveryStatus.IN_TRANSIT);
        assertThat(shipped.shippedAt()).isNotNull();
        assertThat(replay.shippedAt()).isEqualTo(shipped.shippedAt());
    }

    @Test
    void deliveredShipmentCannotBeCancelled() {
        when(deliveryRepository.findByIdForUpdate(4L)).thenReturn(Optional.of(delivery(DeliveryStatus.DELIVERED, PROMISED)));

        assertThatThrownBy(() -> service.cancel(4L)).isInstanceOf(BusinessRuleException.class);
    }

    @Test
    void activeShipmentCanBeRescheduledButNotAClosedOne() {
        Delivery active = delivery(DeliveryStatus.IN_TRANSIT, PROMISED);
        when(deliveryRepository.findByIdForUpdate(4L)).thenReturn(Optional.of(active));

        DeliveryDtos.Response response = service.reschedule(4L, new DeliveryDtos.RescheduleRequest(PROMISED.plusDays(3)));

        assertThat(response.expectedOn()).isEqualTo(PROMISED.plusDays(3));

        Delivery closed = delivery(DeliveryStatus.DELIVERED, PROMISED);
        when(deliveryRepository.findByIdForUpdate(5L)).thenReturn(Optional.of(closed));
        assertThatThrownBy(() -> service.reschedule(5L, new DeliveryDtos.RescheduleRequest(PROMISED)))
                .isInstanceOf(BusinessRuleException.class);
    }

    @Test
    void activeShipmentPastItsDateIsLateWithItsDelay() {
        LocalDate today = LocalDate.now(ZoneOffset.UTC);
        Delivery late = delivery(DeliveryStatus.IN_TRANSIT, today.minusDays(3));
        Delivery onTime = delivery(DeliveryStatus.PLANNED, today.plusDays(2));
        Delivery cancelled = delivery(DeliveryStatus.CANCELLED, today.minusDays(9));

        assertThat(late.isLate(today)).isTrue();
        assertThat(late.delayDays(today)).isEqualTo(3);
        assertThat(onTime.isLate(today)).isFalse();
        assertThat(onTime.delayDays(today)).isZero();
        assertThat(cancelled.isLate(today)).isFalse();
        assertThat(cancelled.delayDays(today)).isZero();
    }

    private static PurchaseOrder order(OrderStatus status, LocalDate expectedDeliveryOn) {
        Supplier supplier = new Supplier();
        supplier.setId(2L);
        supplier.setName("Fournisseur test");
        PurchaseOrder order = new PurchaseOrder();
        order.setId(1L);
        order.setSupplier(supplier);
        order.setProductReference("PAL-001");
        order.setUnit("pcs");
        order.setQuantity(new BigDecimal("13"));
        order.setReceivedQuantity(BigDecimal.ZERO);
        order.setStatus(status);
        order.setExpectedDeliveryOn(expectedDeliveryOn);
        return order;
    }

    private static Delivery delivery(DeliveryStatus status, LocalDate expectedOn) {
        Delivery delivery = new Delivery();
        delivery.setId(4L);
        delivery.setPurchaseOrder(order(OrderStatus.SENT, expectedOn));
        delivery.setQuantity(new BigDecimal("5"));
        delivery.setStatus(status);
        delivery.setExpectedOn(expectedOn);
        delivery.setCreatedBy("tester");
        return delivery;
    }
}
