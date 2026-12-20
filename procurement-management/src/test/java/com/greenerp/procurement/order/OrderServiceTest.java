package com.greenerp.procurement.order;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.greenerp.procurement.common.BusinessRuleException;
import com.greenerp.procurement.delivery.Delivery;
import com.greenerp.procurement.delivery.DeliveryStatus;
import com.greenerp.procurement.offer.SupplierOffer;
import com.greenerp.procurement.request.PurchaseRequest;
import com.greenerp.procurement.supplier.Supplier;
import java.time.ZoneOffset;
import java.util.List;
import com.greenerp.procurement.offer.SupplierOfferRepository;
import java.math.BigDecimal;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class OrderServiceTest {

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
    void partialReceptionKeepsOrderOpen() {
        PurchaseOrder order = sentOrder("13");
        when(orderRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(order));
        when(receptionRepository.save(any(Reception.class))).thenAnswer(call -> call.getArgument(0));

        orderService.receive(1L, receptionOf("5"), "tester");

        assertThat(order.getStatus()).isEqualTo(OrderStatus.PARTIALLY_RECEIVED);
        assertThat(order.getReceivedQuantity()).isEqualByComparingTo("5");
    }

    @Test
    void finalReceptionClosesTheOrder() {
        PurchaseOrder order = sentOrder("13");
        order.setStatus(OrderStatus.PARTIALLY_RECEIVED);
        order.setReceivedQuantity(new BigDecimal("5"));
        when(orderRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(order));
        when(receptionRepository.save(any(Reception.class))).thenAnswer(call -> call.getArgument(0));

        orderService.receive(1L, receptionOf("8"), "tester");

        assertThat(order.getStatus()).isEqualTo(OrderStatus.RECEIVED);
        assertThat(order.getReceivedQuantity()).isEqualByComparingTo("13");
    }

    @Test
    void receptionAboveRemainingQuantityIsRejected() {
        PurchaseOrder order = sentOrder("13");
        when(orderRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(order));

        assertThatThrownBy(() -> orderService.receive(1L, receptionOf("20"), "tester"))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("reste à recevoir");
        verify(receptionRepository, never()).save(any(Reception.class));
    }

    @Test
    void receptionIsRejectedBeforeTheOrderIsSent() {
        PurchaseOrder order = sentOrder("13");
        order.setStatus(OrderStatus.CREATED);
        when(orderRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(order));

        assertThatThrownBy(() -> orderService.receive(1L, receptionOf("5"), "tester"))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("réception impossible");
    }

    @Test
    void receptionWithKnownClientReferenceIsReplayed() {
        PurchaseOrder order = sentOrder("13");
        Reception existing = new Reception();
        existing.setId(7L);
        existing.setPurchaseOrder(order);
        existing.setQuantity(new BigDecimal("5"));
        existing.setClientReference("R1");
        existing.setReceivedBy("tester");
        when(receptionRepository.findByPurchaseOrderIdAndClientReference(1L, "R1")).thenReturn(Optional.of(existing));

        OrderDtos.ReceptionResponse response =
                orderService.receive(1L, new OrderDtos.ReceptionRequest(new BigDecimal("5"), "R1", null, null, null), "tester");

        assertThat(response.id()).isEqualTo(7L);
        verify(orderRepository, never()).findByIdForUpdate(any(Long.class));
    }

    @Test
    void receptionLinkedToADeliveryClosesTheShipmentAndKeepsTheLot() {
        PurchaseOrder order = sentOrder("13");
        Delivery delivery = deliveryOf(order, DeliveryStatus.IN_TRANSIT);
        when(orderRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(order));
        when(deliveryRepository.findById(4L)).thenReturn(Optional.of(delivery));
        when(receptionRepository.save(any(Reception.class))).thenAnswer(call -> call.getArgument(0));

        OrderDtos.ReceptionResponse response = orderService.receive(
                1L, new OrderDtos.ReceptionRequest(new BigDecimal("5"), null, null, 4L, " LOT-7 "), "tester");

        assertThat(delivery.getStatus()).isEqualTo(DeliveryStatus.DELIVERED);
        assertThat(delivery.getDeliveredAt()).isNotNull();
        assertThat(response.deliveryId()).isEqualTo(4L);
        assertThat(response.lotReference()).isEqualTo("LOT-7");
    }

    @Test
    void receptionLinkedToTheDeliveryOfAnotherOrderIsRejected() {
        PurchaseOrder order = sentOrder("13");
        PurchaseOrder other = sentOrder("13");
        other.setId(2L);
        Delivery delivery = deliveryOf(other, DeliveryStatus.IN_TRANSIT);
        when(orderRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(order));
        when(deliveryRepository.findById(4L)).thenReturn(Optional.of(delivery));

        assertThatThrownBy(() -> orderService.receive(
                        1L, new OrderDtos.ReceptionRequest(new BigDecimal("5"), null, null, 4L, null), "tester"))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("n'appartient pas");
        verify(receptionRepository, never()).save(any(Reception.class));
    }

    @Test
    void receptionLinkedToACancelledDeliveryIsRejected() {
        PurchaseOrder order = sentOrder("13");
        Delivery delivery = deliveryOf(order, DeliveryStatus.CANCELLED);
        when(orderRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(order));
        when(deliveryRepository.findById(4L)).thenReturn(Optional.of(delivery));

        assertThatThrownBy(() -> orderService.receive(
                        1L, new OrderDtos.ReceptionRequest(new BigDecimal("5"), null, null, 4L, null), "tester"))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("CANCELLED");
    }

    @Test
    void sendingAnOrderSetsTheExpectedDateFromTheLeadTime() {
        PurchaseOrder order = fullOrder(OrderStatus.CREATED);
        when(orderRepository.findById(1L)).thenReturn(Optional.of(order));

        OrderDtos.Response response = orderService.send(1L);

        assertThat(response.status()).isEqualTo(OrderStatus.SENT);
        assertThat(response.sentAt()).isNotNull();
        assertThat(response.expectedDeliveryOn())
                .isEqualTo(response.sentAt().atZone(ZoneOffset.UTC).toLocalDate().plusDays(7));
    }

    @Test
    void cancellingAnOrderCancelsItsActiveDeliveries() {
        PurchaseOrder order = fullOrder(OrderStatus.SENT);
        Delivery delivery = deliveryOf(order, DeliveryStatus.PLANNED);
        when(orderRepository.findById(1L)).thenReturn(Optional.of(order));
        when(deliveryRepository.findByPurchaseOrderIdAndStatusIn(eq(1L), any())).thenReturn(List.of(delivery));

        orderService.cancel(1L);

        assertThat(order.getStatus()).isEqualTo(OrderStatus.CANCELLED);
        assertThat(delivery.getStatus()).isEqualTo(DeliveryStatus.CANCELLED);
    }

    private Delivery deliveryOf(PurchaseOrder order, DeliveryStatus status) {
        Delivery delivery = new Delivery();
        delivery.setId(4L);
        delivery.setPurchaseOrder(order);
        delivery.setQuantity(new BigDecimal("5"));
        delivery.setStatus(status);
        return delivery;
    }

    private PurchaseOrder fullOrder(OrderStatus status) {
        Supplier supplier = new Supplier();
        supplier.setId(3L);
        supplier.setName("Fournisseur test");
        PurchaseRequest request = new PurchaseRequest();
        request.setId(5L);
        SupplierOffer offer = new SupplierOffer();
        offer.setId(6L);
        PurchaseOrder order = sentOrder("13");
        order.setStatus(status);
        order.setSupplier(supplier);
        order.setPurchaseRequest(request);
        order.setOffer(offer);
        order.setUnitPrice(new BigDecimal("2.10"));
        order.setLeadTimeDays(7);
        order.setTransportMode(com.greenerp.procurement.offer.TransportMode.ROAD);
        return order;
    }

    private OrderDtos.ReceptionRequest receptionOf(String quantity) {
        return new OrderDtos.ReceptionRequest(new BigDecimal(quantity), null, null, null, null);
    }

    private PurchaseOrder sentOrder(String quantity) {
        PurchaseOrder order = new PurchaseOrder();
        order.setId(1L);
        order.setQuantity(new BigDecimal(quantity));
        order.setReceivedQuantity(BigDecimal.ZERO);
        order.setUnit("pcs");
        order.setStatus(OrderStatus.SENT);
        return order;
    }
}
