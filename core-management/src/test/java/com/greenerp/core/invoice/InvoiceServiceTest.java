package com.greenerp.core.invoice;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.greenerp.core.common.BusinessRuleException;
import com.greenerp.core.customer.Customer;
import com.greenerp.core.order.CustomerOrder;
import com.greenerp.core.order.CustomerOrderRepository;
import com.greenerp.core.order.OrderLine;
import com.greenerp.core.order.OrderStatus;
import com.greenerp.core.product.Product;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class InvoiceServiceTest {

    private static final Long ORDER_ID = 10L;
    private static final Long INVOICE_ID = 20L;

    @Mock
    private InvoiceRepository invoiceRepository;
    @Mock
    private CustomerOrderRepository orderRepository;

    @InjectMocks
    private InvoiceService service;

    @Test
    void deliveredOrderIsInvoicedWithAFrozenCopyOfItsLines() {
        CustomerOrder order = deliveredOrder();
        when(orderRepository.findForUpdate(ORDER_ID)).thenReturn(Optional.of(order));
        when(invoiceRepository.findByOrderIdAndStatusNot(ORDER_ID, InvoiceStatus.CANCELLED)).thenReturn(Optional.empty());
        when(invoiceRepository.nextNumber()).thenReturn(3L);
        when(invoiceRepository.save(any(Invoice.class))).thenAnswer(call -> call.getArgument(0));

        InvoiceDtos.Issued issued = service.issue(new InvoiceDtos.IssueRequest(ORDER_ID, null), "tester");

        assertThat(issued.created()).isTrue();
        InvoiceDtos.Response invoice = issued.invoice();
        assertThat(invoice.number()).isEqualTo("FAC-000003");
        assertThat(invoice.status()).isEqualTo(InvoiceStatus.ISSUED);
        assertThat(invoice.orderNumber()).isEqualTo("CMD-000010");
        assertThat(invoice.customerName()).isEqualTo("Client test");
        assertThat(invoice.totalAmount()).isEqualByComparingTo("25.00");
        assertThat(invoice.dueOn()).isEqualTo(invoice.issuedOn().plusDays(InvoiceService.DEFAULT_PAYMENT_TERMS_DAYS));
        assertThat(invoice.lines()).hasSize(1);
        assertThat(invoice.lines().get(0).productReference()).isEqualTo("P-001");
        assertThat(invoice.lines().get(0).lineTotal()).isEqualByComparingTo("25.00");
    }

    @Test
    void customPaymentTermsSetTheDueDate() {
        when(orderRepository.findForUpdate(ORDER_ID)).thenReturn(Optional.of(deliveredOrder()));
        when(invoiceRepository.findByOrderIdAndStatusNot(ORDER_ID, InvoiceStatus.CANCELLED)).thenReturn(Optional.empty());
        when(invoiceRepository.save(any(Invoice.class))).thenAnswer(call -> call.getArgument(0));

        InvoiceDtos.Response invoice = service.issue(new InvoiceDtos.IssueRequest(ORDER_ID, 0), "tester").invoice();

        assertThat(invoice.dueOn()).isEqualTo(invoice.issuedOn());
    }

    @Test
    void invoicingAnAlreadyInvoicedOrderReturnsTheExistingInvoice() {
        CustomerOrder order = deliveredOrder();
        Invoice existing = invoice(InvoiceStatus.ISSUED, LocalDate.now(ZoneOffset.UTC).plusDays(10));
        existing.setOrder(order);
        when(orderRepository.findForUpdate(ORDER_ID)).thenReturn(Optional.of(order));
        when(invoiceRepository.findByOrderIdAndStatusNot(ORDER_ID, InvoiceStatus.CANCELLED)).thenReturn(Optional.of(existing));

        InvoiceDtos.Issued issued = service.issue(new InvoiceDtos.IssueRequest(ORDER_ID, null), "tester");

        assertThat(issued.created()).isFalse();
        assertThat(issued.invoice().number()).isEqualTo("FAC-000001");
        verify(invoiceRepository, never()).save(any(Invoice.class));
    }

    @Test
    void orderThatIsNotDeliveredCannotBeInvoiced() {
        CustomerOrder order = deliveredOrder();
        order.setStatus(OrderStatus.CONFIRMED);
        when(orderRepository.findForUpdate(ORDER_ID)).thenReturn(Optional.of(order));

        assertThatThrownBy(() -> service.issue(new InvoiceDtos.IssueRequest(ORDER_ID, null), "tester"))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("confirmée");
        verify(invoiceRepository, never()).save(any(Invoice.class));
    }

    @Test
    void issuedInvoiceCanBePaidAndReplayingKeepsThePaymentDate() {
        Invoice invoice = invoice(InvoiceStatus.ISSUED, LocalDate.now(ZoneOffset.UTC).plusDays(10));
        when(invoiceRepository.findForUpdate(INVOICE_ID)).thenReturn(Optional.of(invoice));

        InvoiceDtos.Response paid = service.markPaid(INVOICE_ID);
        InvoiceDtos.Response replay = service.markPaid(INVOICE_ID);

        assertThat(paid.status()).isEqualTo(InvoiceStatus.PAID);
        assertThat(paid.paidAt()).isNotNull();
        assertThat(replay.paidAt()).isEqualTo(paid.paidAt());
        assertThat(paid.paidAt()).isEqualTo(paid.paidAt().truncatedTo(ChronoUnit.MICROS));
    }

    @Test
    void paidInvoiceCannotBeCancelled() {
        Invoice invoice = invoice(InvoiceStatus.PAID, LocalDate.now(ZoneOffset.UTC));
        when(invoiceRepository.findForUpdate(INVOICE_ID)).thenReturn(Optional.of(invoice));

        assertThatThrownBy(() -> service.cancel(INVOICE_ID))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("payée");
    }

    @Test
    void issuedInvoiceCanBeCancelled() {
        Invoice invoice = invoice(InvoiceStatus.ISSUED, LocalDate.now(ZoneOffset.UTC));
        when(invoiceRepository.findForUpdate(INVOICE_ID)).thenReturn(Optional.of(invoice));

        InvoiceDtos.Response cancelled = service.cancel(INVOICE_ID);

        assertThat(cancelled.status()).isEqualTo(InvoiceStatus.CANCELLED);
        assertThat(cancelled.cancelledAt()).isNotNull();
    }

    @Test
    void overdueFlagOnlyAppliesToUnpaidInvoicesPastTheirDueDate() {
        LocalDate yesterday = LocalDate.now(ZoneOffset.UTC).minusDays(1);

        assertThat(invoice(InvoiceStatus.ISSUED, yesterday).isOverdue(LocalDate.now(ZoneOffset.UTC))).isTrue();
        assertThat(invoice(InvoiceStatus.ISSUED, LocalDate.now(ZoneOffset.UTC)).isOverdue(LocalDate.now(ZoneOffset.UTC))).isFalse();
        assertThat(invoice(InvoiceStatus.PAID, yesterday).isOverdue(LocalDate.now(ZoneOffset.UTC))).isFalse();
    }

    private static CustomerOrder deliveredOrder() {
        Customer customer = new Customer();
        customer.setId(1L);
        customer.setCode("C-001");
        customer.setName("Client test");
        Product product = new Product();
        product.setId(1L);
        product.setReference("P-001");
        product.setName("Palette");
        product.setUnit("pcs");
        OrderLine line = new OrderLine();
        line.setProduct(product);
        line.setQuantity(new BigDecimal("2.5"));
        line.setUnitPrice(new BigDecimal("10.00"));
        CustomerOrder order = new CustomerOrder();
        order.setId(ORDER_ID);
        order.setNumber("CMD-000010");
        order.setStatus(OrderStatus.DELIVERED);
        order.setCurrency("EUR");
        order.setCustomer(customer);
        order.setTotalAmount(new BigDecimal("25.00"));
        line.setOrder(order);
        order.getLines().add(line);
        return order;
    }

    private static Invoice invoice(InvoiceStatus status, LocalDate dueOn) {
        Invoice invoice = new Invoice();
        invoice.setId(INVOICE_ID);
        invoice.setNumber("FAC-000001");
        invoice.setStatus(status);
        invoice.setCurrency("EUR");
        invoice.setTotalAmount(new BigDecimal("25.00"));
        invoice.setIssuedOn(LocalDate.now(ZoneOffset.UTC));
        invoice.setDueOn(dueOn);
        invoice.setCreatedBy("tester");
        invoice.setCustomerName("Client test");
        invoice.setCustomer(deliveredOrder().getCustomer());
        invoice.setOrder(deliveredOrder());
        return invoice;
    }
}
