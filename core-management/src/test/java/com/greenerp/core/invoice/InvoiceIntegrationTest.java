package com.greenerp.core.invoice;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.greenerp.core.AbstractIntegrationTest;
import com.greenerp.core.category.Category;
import com.greenerp.core.category.CategoryRepository;
import com.greenerp.core.customer.CustomerDtos;
import com.greenerp.core.customer.CustomerService;
import com.greenerp.core.order.OrderDtos;
import com.greenerp.core.order.OrderService;
import com.greenerp.core.order.SalesSummaryDtos;
import com.greenerp.core.order.SalesSummaryService;
import com.greenerp.core.product.Product;
import com.greenerp.core.product.ProductRepository;
import com.greenerp.core.stock.StockDtos;
import com.greenerp.core.stock.StockService;
import com.greenerp.core.warehouse.Warehouse;
import com.greenerp.core.warehouse.WarehouseRepository;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.transaction.annotation.Transactional;

@Transactional
class InvoiceIntegrationTest extends AbstractIntegrationTest {

    private static final String USER = "tester";

    @Autowired
    private CategoryRepository categoryRepository;
    @Autowired
    private ProductRepository productRepository;
    @Autowired
    private WarehouseRepository warehouseRepository;
    @Autowired
    private InvoiceRepository invoiceRepository;
    @Autowired
    private CustomerService customerService;
    @Autowired
    private OrderService orderService;
    @Autowired
    private InvoiceService invoiceService;
    @Autowired
    private StockService stockService;
    @Autowired
    private SalesSummaryService salesSummaryService;

    private Product product;
    private Warehouse warehouse;
    private Long customerId;

    @BeforeEach
    void setUp() {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        Category category = new Category();
        category.setName("Catégorie " + suffix);
        categoryRepository.save(category);
        product = new Product();
        product.setReference("P-" + suffix);
        product.setName("Etagère " + suffix);
        product.setCategory(category);
        product.setUnit("pcs");
        product.setMinimumThreshold(BigDecimal.ZERO);
        productRepository.save(product);
        warehouse = new Warehouse();
        warehouse.setCode("WH-" + suffix);
        warehouse.setName("Entrepôt " + suffix);
        warehouseRepository.save(warehouse);
        stockService.recordEntry(
                new StockDtos.EntryRequest(product.getId(), warehouse.getId(), new BigDecimal("50"), "Stock initial", null, null), USER);
        customerId = customerService.create(new CustomerDtos.Request("C-" + suffix, "Client " + suffix, null, null, null)).id();
    }

    @Test
    void invoiceFreezesTheDeliveredOrderAndIsIssuedOnlyOnce() {
        Long orderId = deliveredOrder("4", "25");

        InvoiceDtos.Issued first = invoiceService.issue(new InvoiceDtos.IssueRequest(orderId, null), USER);
        InvoiceDtos.Issued replay = invoiceService.issue(new InvoiceDtos.IssueRequest(orderId, null), USER);

        assertThat(first.created()).isTrue();
        assertThat(first.invoice().number()).matches("FAC-\\d{6}");
        assertThat(first.invoice().totalAmount()).isEqualByComparingTo("100");
        assertThat(first.invoice().lines()).hasSize(1);
        assertThat(replay.created()).isFalse();
        assertThat(replay.invoice().id()).isEqualTo(first.invoice().id());
    }

    @Test
    void summaryAggregatesInvoicedPaidAndOutstandingAmountsFromTheDatabase() {
        InvoiceDtos.Response paid = invoiceService.issue(new InvoiceDtos.IssueRequest(deliveredOrder("4", "25"), null), USER).invoice();
        invoiceService.issue(new InvoiceDtos.IssueRequest(deliveredOrder("2", "25"), null), USER);
        invoiceService.markPaid(paid.id());
        LocalDate today = LocalDate.now(ZoneOffset.UTC);

        SalesSummaryDtos.Summary summary = salesSummaryService.summarize(today, today);

        assertThat(summary.deliveredOrders()).isEqualTo(2);
        assertThat(amountOf(summary.revenueByCurrency())).isEqualByComparingTo("150");
        assertThat(amountOf(summary.invoicedByCurrency())).isEqualByComparingTo("150");
        assertThat(summary.invoicedByCurrency().get(0).invoices()).isEqualTo(2);
        assertThat(summary.paidByCurrency().get(0).amount()).isEqualByComparingTo("100");
        assertThat(summary.outstandingByCurrency().get(0).amount()).isEqualByComparingTo("50");
        assertThat(summary.overdueInvoices()).isZero();
        assertThat(summary.topProducts()).hasSize(1);
        assertThat(summary.topProducts().get(0).quantity()).isEqualByComparingTo("6");
        assertThat(summary.topProducts().get(0).revenue()).isEqualByComparingTo("150");
    }

    @Test
    void cancelledInvoiceIsExcludedFromTheSummaryAndAllowsANewOne() {
        Long orderId = deliveredOrder("4", "25");
        InvoiceDtos.Response first = invoiceService.issue(new InvoiceDtos.IssueRequest(orderId, null), USER).invoice();
        invoiceService.cancel(first.id());

        InvoiceDtos.Issued second = invoiceService.issue(new InvoiceDtos.IssueRequest(orderId, null), USER);

        assertThat(second.created()).isTrue();
        assertThat(second.invoice().id()).isNotEqualTo(first.id());
        LocalDate today = LocalDate.now(ZoneOffset.UTC);
        assertThat(amountOf(salesSummaryService.summarize(today, today).invoicedByCurrency())).isEqualByComparingTo("100");
    }

    @Test
    void invoiceOfAnOrderThatIsNotDeliveredIsRejected() {
        Long orderId = orderService.create(newOrder("1", "10"), USER).id();

        assertThatThrownBy(() -> invoiceService.issue(new InvoiceDtos.IssueRequest(orderId, null), USER))
                .hasMessageContaining("livrée");
    }

    @Test
    void databaseRejectsASecondActiveInvoiceForTheSameOrder() {
        InvoiceDtos.Response issued =
                invoiceService.issue(new InvoiceDtos.IssueRequest(deliveredOrder("4", "25"), null), USER).invoice();
        Invoice existing = invoiceRepository.findById(issued.id()).orElseThrow();
        Invoice duplicate = new Invoice();
        duplicate.setNumber("FAC-DUPLICATE");
        duplicate.setOrder(existing.getOrder());
        duplicate.setCustomer(existing.getCustomer());
        duplicate.setCustomerName(existing.getCustomerName());
        duplicate.setStatus(InvoiceStatus.ISSUED);
        duplicate.setCurrency("EUR");
        duplicate.setTotalAmount(new BigDecimal("100"));
        duplicate.setIssuedOn(existing.getIssuedOn());
        duplicate.setDueOn(existing.getDueOn());
        duplicate.setCreatedBy(USER);

        assertThatThrownBy(() -> invoiceRepository.saveAndFlush(duplicate)).isInstanceOf(DataIntegrityViolationException.class);
    }

    private Long deliveredOrder(String quantity, String unitPrice) {
        Long orderId = orderService.create(newOrder(quantity, unitPrice), USER).id();
        orderService.confirm(orderId);
        orderService.deliver(orderId, USER);
        return orderId;
    }

    private OrderDtos.Request newOrder(String quantity, String unitPrice) {
        return new OrderDtos.Request(
                customerId, warehouse.getId(), "EUR", null,
                List.of(new OrderDtos.LineRequest(product.getId(), new BigDecimal(quantity), new BigDecimal(unitPrice))));
    }

    private static BigDecimal amountOf(List<?> amounts) {
        Object first = amounts.get(0);
        if (first instanceof SalesSummaryDtos.Revenue revenue) {
            return revenue.revenue();
        }
        return ((SalesSummaryDtos.InvoiceAmount) first).amount();
    }
}
