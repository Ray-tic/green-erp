package com.greenerp.core.order;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

import com.greenerp.core.common.BusinessRuleException;
import com.greenerp.core.invoice.InvoiceRepository;
import com.greenerp.core.invoice.InvoiceStatus;
import com.greenerp.core.product.Product;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class SalesSummaryServiceTest {

    private static final LocalDate FROM = LocalDate.of(2026, 12, 1);
    private static final LocalDate TO = LocalDate.of(2026, 12, 19);

    @Mock
    private CustomerOrderRepository orderRepository;
    @Mock
    private InvoiceRepository invoiceRepository;

    @InjectMocks
    private SalesSummaryService service;

    @Test
    void revenueIsSummedPerCurrencyAndNeverMixed() {
        givenDelivered(
                order("EUR", line(product(1L, "P-001"), "2", "10.00")),
                order("EUR", line(product(1L, "P-001"), "1", "10.00")),
                order("USD", line(product(1L, "P-001"), "5", "4.00")));

        SalesSummaryDtos.Summary summary = service.summarize(FROM, TO);

        assertThat(summary.deliveredOrders()).isEqualTo(3);
        assertThat(summary.revenueByCurrency()).extracting(SalesSummaryDtos.Revenue::currency).containsExactly("EUR", "USD");
        assertThat(summary.revenueByCurrency().get(0).revenue()).isEqualByComparingTo("30.00");
        assertThat(summary.revenueByCurrency().get(0).deliveredOrders()).isEqualTo(2);
        assertThat(summary.revenueByCurrency().get(1).revenue()).isEqualByComparingTo("20.00");
    }

    @Test
    void topProductsAreRankedByRevenueAndLimitedPerCurrency() {
        List<OrderLine> lines = new ArrayList<>();
        for (long id = 1; id <= 7; id++) {
            lines.add(line(product(id, "P-00" + id), "1", String.valueOf(id * 10)));
        }
        givenDelivered(order("EUR", lines.toArray(OrderLine[]::new)));

        SalesSummaryDtos.Summary summary = service.summarize(FROM, TO);

        assertThat(summary.topProducts()).hasSize(SalesSummaryService.TOP_PRODUCTS_PER_CURRENCY);
        assertThat(summary.topProducts()).extracting(SalesSummaryDtos.TopProduct::productReference)
                .containsExactly("P-007", "P-006", "P-005", "P-004", "P-003");
    }

    @Test
    void sameProductAcrossOrdersIsAggregated() {
        givenDelivered(
                order("EUR", line(product(1L, "P-001"), "2", "10.00")),
                order("EUR", line(product(1L, "P-001"), "3", "10.00")));

        SalesSummaryDtos.TopProduct top = service.summarize(FROM, TO).topProducts().get(0);

        assertThat(top.quantity()).isEqualByComparingTo("5");
        assertThat(top.revenue()).isEqualByComparingTo("50.00");
    }

    @Test
    void periodWithoutDeliveryHasNoRevenueRowInsteadOfAZero() {
        givenDelivered();

        SalesSummaryDtos.Summary summary = service.summarize(FROM, TO);

        assertThat(summary.deliveredOrders()).isZero();
        assertThat(summary.revenueByCurrency()).isEmpty();
        assertThat(summary.topProducts()).isEmpty();
        assertThat(summary.ordersCreatedByStatus()).containsEntry(OrderStatus.DRAFT, 0L);
    }

    @Test
    void ordersCreatedAreCountedByStatusAndOpenOrdersAreReported() {
        givenSummary(List.<Object[]>of(new Object[] {OrderStatus.CONFIRMED, 4L}), 6L);

        SalesSummaryDtos.Summary summary = service.summarize(FROM, TO);

        assertThat(summary.ordersCreatedByStatus()).containsEntry(OrderStatus.CONFIRMED, 4L);
        assertThat(summary.openOrders()).isEqualTo(6);
    }

    @Test
    void invoicedPaidAndOutstandingAmountsAreReportedPerCurrency() {
        givenDelivered();
        when(invoiceRepository.totalsIssuedBetween(FROM, TO, InvoiceStatus.CANCELLED))
                .thenReturn(List.<Object[]>of(new Object[] {"USD", new BigDecimal("20.00"), 1L}, new Object[] {"EUR", new BigDecimal("150.00"), 2L}));
        when(invoiceRepository.totalsPaidBetween(eq(InvoiceStatus.PAID), any(), any()))
                .thenReturn(List.<Object[]>of(new Object[] {"EUR", new BigDecimal("50.00"), 1L}));
        when(invoiceRepository.totalsByStatus(InvoiceStatus.ISSUED))
                .thenReturn(List.<Object[]>of(new Object[] {"EUR", new BigDecimal("100.00"), 1L}));
        when(invoiceRepository.countByStatusAndDueOnBefore(eq(InvoiceStatus.ISSUED), any())).thenReturn(1L);

        SalesSummaryDtos.Summary summary = service.summarize(FROM, TO);

        assertThat(summary.invoicedByCurrency()).extracting(SalesSummaryDtos.InvoiceAmount::currency).containsExactly("EUR", "USD");
        assertThat(summary.invoicedByCurrency().get(0).amount()).isEqualByComparingTo("150.00");
        assertThat(summary.invoicedByCurrency().get(0).invoices()).isEqualTo(2);
        assertThat(summary.paidByCurrency().get(0).amount()).isEqualByComparingTo("50.00");
        assertThat(summary.outstandingByCurrency().get(0).amount()).isEqualByComparingTo("100.00");
        assertThat(summary.overdueInvoices()).isEqualTo(1);
    }

    @Test
    void periodWithoutInvoiceHasNoInvoiceAmountRows() {
        givenDelivered();

        SalesSummaryDtos.Summary summary = service.summarize(FROM, TO);

        assertThat(summary.invoicedByCurrency()).isEmpty();
        assertThat(summary.paidByCurrency()).isEmpty();
        assertThat(summary.outstandingByCurrency()).isEmpty();
        assertThat(summary.overdueInvoices()).isZero();
    }

    @Test
    void endBeforeStartIsRejected() {
        assertThatThrownBy(() -> service.summarize(TO, FROM)).isInstanceOf(BusinessRuleException.class);
    }

    private void givenDelivered(CustomerOrder... orders) {
        givenSummary(List.of(), 0L, orders);
    }

    private void givenSummary(List<Object[]> createdByStatus, long openOrders, CustomerOrder... orders) {
        when(orderRepository.findByStatusDeliveredBetween(eq(OrderStatus.DELIVERED), any(), any()))
                .thenReturn(List.of(orders));
        when(orderRepository.countCreatedByStatus(any(), any())).thenReturn(createdByStatus);
        when(orderRepository.countByStatusIn(OrderStatus.OPEN)).thenReturn(openOrders);
    }

    private static CustomerOrder order(String currency, OrderLine... lines) {
        CustomerOrder order = new CustomerOrder();
        order.setCurrency(currency);
        order.setStatus(OrderStatus.DELIVERED);
        List<OrderLine> orderLines = List.of(lines);
        orderLines.forEach(line -> line.setOrder(order));
        order.getLines().addAll(orderLines);
        order.setTotalAmount(orderLines.stream().map(OrderLine::lineTotal).reduce(BigDecimal.ZERO, BigDecimal::add));
        return order;
    }

    private static OrderLine line(Product product, String quantity, String unitPrice) {
        OrderLine line = new OrderLine();
        line.setProduct(product);
        line.setQuantity(new BigDecimal(quantity));
        line.setUnitPrice(new BigDecimal(unitPrice));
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
}
