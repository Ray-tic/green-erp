package com.greenerp.core.order;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

public final class SalesSummaryDtos {

    private SalesSummaryDtos() {
    }

    public record Revenue(String currency, BigDecimal revenue, long deliveredOrders) {
    }

    public record TopProduct(
            String currency,
            Long productId,
            String productReference,
            String productName,
            String unit,
            BigDecimal quantity,
            BigDecimal revenue) {
    }

    public record InvoiceAmount(String currency, BigDecimal amount, long invoices) {
    }

    public record Summary(
            LocalDate from,
            LocalDate to,
            Map<OrderStatus, Long> ordersCreatedByStatus,
            long openOrders,
            long deliveredOrders,
            List<Revenue> revenueByCurrency,
            List<TopProduct> topProducts,
            List<InvoiceAmount> invoicedByCurrency,
            List<InvoiceAmount> paidByCurrency,
            List<InvoiceAmount> outstandingByCurrency,
            long overdueInvoices) {
    }
}
