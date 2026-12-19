package com.greenerp.core.order;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.greenerp.core.common.BusinessRuleException;
import com.greenerp.core.customer.Customer;
import com.greenerp.core.customer.CustomerRepository;
import com.greenerp.core.product.Product;
import com.greenerp.core.product.ProductRepository;
import com.greenerp.core.stock.StockDtos;
import com.greenerp.core.stock.StockService;
import com.greenerp.core.warehouse.Warehouse;
import com.greenerp.core.warehouse.WarehouseRepository;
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
class OrderServiceTest {

    private static final Long ORDER_ID = 10L;

    @Mock
    private CustomerOrderRepository orderRepository;
    @Mock
    private CustomerRepository customerRepository;
    @Mock
    private WarehouseRepository warehouseRepository;
    @Mock
    private ProductRepository productRepository;
    @Mock
    private StockService stockService;

    @InjectMocks
    private OrderService service;

    @Test
    void creatingAnOrderBuildsADraftWithTheComputedTotal() {
        givenCustomerAndWarehouse();
        when(productRepository.findById(5L)).thenReturn(Optional.of(product(5L, "P-005")));
        when(productRepository.findById(6L)).thenReturn(Optional.of(product(6L, "P-006")));
        when(orderRepository.nextNumber()).thenReturn(7L);
        when(orderRepository.save(any(CustomerOrder.class))).thenAnswer(call -> call.getArgument(0));

        OrderDtos.Response response = service.create(request(line(5L, "2.5", "10.00"), line(6L, "1", "3.33")), "tester");

        assertThat(response.number()).isEqualTo("CMD-000007");
        assertThat(response.status()).isEqualTo(OrderStatus.DRAFT);
        assertThat(response.currency()).isEqualTo("EUR");
        assertThat(response.totalAmount()).isEqualByComparingTo("28.33");
        assertThat(response.lines()).hasSize(2);
        assertThat(response.createdBy()).isEqualTo("tester");
    }

    @Test
    void sameProductOnTwoLinesIsRejected() {
        givenCustomerAndWarehouse();
        when(productRepository.findById(5L)).thenReturn(Optional.of(product(5L, "P-005")));

        assertThatThrownBy(() -> service.create(request(line(5L, "1", "10"), line(5L, "2", "10")), "tester"))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("plusieurs fois");
    }

    @Test
    void confirmedOrderCannotBeModified() {
        CustomerOrder order = order(OrderStatus.CONFIRMED, line(product(1L, "P-001"), "3"));
        when(orderRepository.findForUpdate(ORDER_ID)).thenReturn(Optional.of(order));

        assertThatThrownBy(() -> service.update(ORDER_ID, request(line(1L, "1", "10"))))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("brouillon");
    }

    @Test
    void confirmationRefusesAnInactiveProduct() {
        Product inactive = product(1L, "P-001");
        inactive.setActive(false);
        CustomerOrder order = order(OrderStatus.DRAFT, line(inactive, "3"));
        when(orderRepository.findForUpdate(ORDER_ID)).thenReturn(Optional.of(order));

        assertThatThrownBy(() -> service.confirm(ORDER_ID))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("P-001");
        assertThat(order.getStatus()).isEqualTo(OrderStatus.DRAFT);
    }

    @Test
    void confirmationMovesADraftToConfirmed() {
        CustomerOrder order = order(OrderStatus.DRAFT, line(product(1L, "P-001"), "3"));
        when(orderRepository.findForUpdate(ORDER_ID)).thenReturn(Optional.of(order));

        OrderDtos.Response response = service.confirm(ORDER_ID);

        assertThat(response.status()).isEqualTo(OrderStatus.CONFIRMED);
        assertThat(response.confirmedAt()).isNotNull();
    }

    @Test
    void deliveryRecordsOneIdempotentExitPerLineInProductOrder() {
        CustomerOrder order = order(
                OrderStatus.CONFIRMED, line(product(2L, "P-002"), "4"), line(product(1L, "P-001"), "3"));
        when(orderRepository.findForUpdate(ORDER_ID)).thenReturn(Optional.of(order));

        OrderDtos.Response response = service.deliver(ORDER_ID, "tester");

        ArgumentCaptor<StockDtos.ExitRequest> exits = ArgumentCaptor.forClass(StockDtos.ExitRequest.class);
        verify(stockService, times(2)).recordExit(exits.capture(), org.mockito.ArgumentMatchers.eq("tester"));
        assertThat(exits.getAllValues()).extracting(StockDtos.ExitRequest::productId).containsExactly(1L, 2L);
        assertThat(exits.getAllValues()).allSatisfy(exit -> {
            assertThat(exit.externalReference()).isEqualTo("ORDER-CMD-000010");
            assertThat(exit.warehouseId()).isEqualTo(1L);
        });
        assertThat(response.status()).isEqualTo(OrderStatus.DELIVERED);
        assertThat(response.deliveredAt()).isNotNull();
    }

    @Test
    void replayingTheDeliveryOfADeliveredOrderDoesNotTouchTheStock() {
        CustomerOrder order = order(OrderStatus.DELIVERED, line(product(1L, "P-001"), "3"));
        when(orderRepository.findForUpdate(ORDER_ID)).thenReturn(Optional.of(order));

        OrderDtos.Response response = service.deliver(ORDER_ID, "tester");

        assertThat(response.status()).isEqualTo(OrderStatus.DELIVERED);
        verifyNoInteractions(stockService);
    }

    @Test
    void draftOrderCannotBeDelivered() {
        CustomerOrder order = order(OrderStatus.DRAFT, line(product(1L, "P-001"), "3"));
        when(orderRepository.findForUpdate(ORDER_ID)).thenReturn(Optional.of(order));

        assertThatThrownBy(() -> service.deliver(ORDER_ID, "tester"))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("brouillon");
        verifyNoInteractions(stockService);
    }

    @Test
    void insufficientStockLeavesTheOrderConfirmed() {
        CustomerOrder order = order(OrderStatus.CONFIRMED, line(product(1L, "P-001"), "300"));
        when(orderRepository.findForUpdate(ORDER_ID)).thenReturn(Optional.of(order));
        doThrow(new BusinessRuleException("Stock insuffisant pour P-001")).when(stockService)
                .recordExit(any(StockDtos.ExitRequest.class), any(String.class));

        assertThatThrownBy(() -> service.deliver(ORDER_ID, "tester"))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("Stock insuffisant");
        assertThat(order.getStatus()).isEqualTo(OrderStatus.CONFIRMED);
        assertThat(order.getDeliveredAt()).isNull();
    }

    @Test
    void deliveredOrderCannotBeCancelled() {
        CustomerOrder order = order(OrderStatus.DELIVERED, line(product(1L, "P-001"), "3"));
        when(orderRepository.findForUpdate(ORDER_ID)).thenReturn(Optional.of(order));

        assertThatThrownBy(() -> service.cancel(ORDER_ID))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("livrée");
    }

    @Test
    void confirmedOrderCanBeCancelled() {
        CustomerOrder order = order(OrderStatus.CONFIRMED, line(product(1L, "P-001"), "3"));
        when(orderRepository.findForUpdate(ORDER_ID)).thenReturn(Optional.of(order));

        OrderDtos.Response response = service.cancel(ORDER_ID);

        assertThat(response.status()).isEqualTo(OrderStatus.CANCELLED);
        assertThat(response.cancelledAt()).isNotNull();
        verifyNoInteractions(stockService);
    }

    private void givenCustomerAndWarehouse() {
        when(customerRepository.findById(1L)).thenReturn(Optional.of(customer()));
        when(warehouseRepository.findById(1L)).thenReturn(Optional.of(warehouse()));
    }

    private static OrderDtos.Request request(OrderDtos.LineRequest... lines) {
        return new OrderDtos.Request(1L, 1L, null, null, List.of(lines));
    }

    private static OrderDtos.LineRequest line(Long productId, String quantity, String unitPrice) {
        return new OrderDtos.LineRequest(productId, new BigDecimal(quantity), new BigDecimal(unitPrice));
    }

    private static CustomerOrder order(OrderStatus status, OrderLine... lines) {
        CustomerOrder order = new CustomerOrder();
        order.setId(ORDER_ID);
        order.setNumber("CMD-000010");
        order.setStatus(status);
        order.setCurrency("EUR");
        order.setCreatedBy("tester");
        order.setCustomer(customer());
        order.setWarehouse(warehouse());
        for (OrderLine line : lines) {
            line.setOrder(order);
            order.getLines().add(line);
        }
        return order;
    }

    private static OrderLine line(Product product, String quantity) {
        OrderLine line = new OrderLine();
        line.setProduct(product);
        line.setQuantity(new BigDecimal(quantity));
        line.setUnitPrice(new BigDecimal("10.00"));
        return line;
    }

    private static Product product(Long id, String reference) {
        Product product = new Product();
        product.setId(id);
        product.setReference(reference);
        product.setName("Produit " + reference);
        product.setUnit("pcs");
        return product;
    }

    private static Customer customer() {
        Customer customer = new Customer();
        customer.setId(1L);
        customer.setCode("C-001");
        customer.setName("Client test");
        return customer;
    }

    private static Warehouse warehouse() {
        Warehouse warehouse = new Warehouse();
        warehouse.setId(1L);
        warehouse.setCode("WH-01");
        warehouse.setName("Entrepôt principal");
        return warehouse;
    }
}
