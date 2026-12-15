package com.greenerp.procurement.order;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.greenerp.procurement.common.BusinessRuleException;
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
                orderService.receive(1L, new OrderDtos.ReceptionRequest(new BigDecimal("5"), "R1", null), "tester");

        assertThat(response.id()).isEqualTo(7L);
        verify(orderRepository, never()).findByIdForUpdate(any(Long.class));
    }

    private OrderDtos.ReceptionRequest receptionOf(String quantity) {
        return new OrderDtos.ReceptionRequest(new BigDecimal(quantity), null, null);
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
