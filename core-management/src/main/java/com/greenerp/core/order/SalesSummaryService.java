package com.greenerp.core.order;

import com.greenerp.core.common.BusinessRuleException;
import com.greenerp.core.invoice.InvoiceRepository;
import com.greenerp.core.invoice.InvoiceStatus;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

// Le chiffre d'affaires ne compte que les commandes livrées, par date de livraison. Les montants de devises
// différentes ne sont jamais additionnés.
@Service
@RequiredArgsConstructor
public class SalesSummaryService {

    static final int TOP_PRODUCTS_PER_CURRENCY = 5;

    private final CustomerOrderRepository orderRepository;
    private final InvoiceRepository invoiceRepository;

    @Transactional(readOnly = true)
    public SalesSummaryDtos.Summary summarize(LocalDate from, LocalDate to) {
        if (to.isBefore(from)) {
            throw new BusinessRuleException("La date de fin doit être postérieure ou égale à la date de début");
        }
        Instant start = from.atStartOfDay(ZoneOffset.UTC).toInstant();
        Instant end = to.plusDays(1).atStartOfDay(ZoneOffset.UTC).toInstant();

        List<CustomerOrder> delivered = orderRepository.findByStatusDeliveredBetween(OrderStatus.DELIVERED, start, end);
        return new SalesSummaryDtos.Summary(
                from,
                to,
                createdByStatus(start, end),
                orderRepository.countByStatusIn(OrderStatus.OPEN),
                delivered.size(),
                revenueByCurrency(delivered),
                topProducts(delivered),
                amounts(invoiceRepository.totalsIssuedBetween(from, to, InvoiceStatus.CANCELLED)),
                amounts(invoiceRepository.totalsPaidBetween(InvoiceStatus.PAID, start, end)),
                amounts(invoiceRepository.totalsByStatus(InvoiceStatus.ISSUED)),
                invoiceRepository.countByStatusAndDueOnBefore(InvoiceStatus.ISSUED, LocalDate.now(ZoneOffset.UTC)));
    }

    // Facturé et payé sont bornés à la période ; le solde à encaisser et les retards sont à la date de collecte.
    private static List<SalesSummaryDtos.InvoiceAmount> amounts(List<Object[]> rows) {
        return rows.stream()
                .map(row -> new SalesSummaryDtos.InvoiceAmount(
                        (String) row[0], (BigDecimal) row[1], ((Number) row[2]).longValue()))
                .sorted(Comparator.comparing(SalesSummaryDtos.InvoiceAmount::currency))
                .toList();
    }

    private Map<OrderStatus, Long> createdByStatus(Instant start, Instant end) {
        Map<OrderStatus, Long> counts = new EnumMap<>(OrderStatus.class);
        for (OrderStatus status : OrderStatus.values()) {
            counts.put(status, 0L);
        }
        for (Object[] row : orderRepository.countCreatedByStatus(start, end)) {
            counts.put((OrderStatus) row[0], ((Number) row[1]).longValue());
        }
        return counts;
    }

    private static List<SalesSummaryDtos.Revenue> revenueByCurrency(List<CustomerOrder> delivered) {
        Map<String, BigDecimal> revenue = new TreeMap<>();
        Map<String, Long> orders = new TreeMap<>();
        for (CustomerOrder order : delivered) {
            revenue.merge(order.getCurrency(), order.getTotalAmount(), BigDecimal::add);
            orders.merge(order.getCurrency(), 1L, Long::sum);
        }
        return revenue.entrySet().stream()
                .map(entry -> new SalesSummaryDtos.Revenue(entry.getKey(), entry.getValue(), orders.get(entry.getKey())))
                .toList();
    }

    private static List<SalesSummaryDtos.TopProduct> topProducts(List<CustomerOrder> delivered) {
        Map<String, Map<Long, ProductTotals>> byCurrency = new TreeMap<>();
        for (CustomerOrder order : delivered) {
            Map<Long, ProductTotals> totals = byCurrency.computeIfAbsent(order.getCurrency(), currency -> new TreeMap<>());
            for (OrderLine line : order.getLines()) {
                totals.computeIfAbsent(line.getProduct().getId(), id -> new ProductTotals(line))
                        .add(line.getQuantity(), line.lineTotal());
            }
        }
        return byCurrency.entrySet().stream()
                .flatMap(entry -> entry.getValue().values().stream()
                        .sorted(Comparator.comparing(ProductTotals::revenue).reversed()
                                .thenComparing(ProductTotals::reference))
                        .limit(TOP_PRODUCTS_PER_CURRENCY)
                        .map(totals -> totals.toDto(entry.getKey())))
                .toList();
    }

    private static final class ProductTotals {

        private final Long productId;
        private final String reference;
        private final String name;
        private final String unit;
        private BigDecimal quantity = BigDecimal.ZERO;
        private BigDecimal revenue = BigDecimal.ZERO;

        ProductTotals(OrderLine line) {
            this.productId = line.getProduct().getId();
            this.reference = line.getProduct().getReference();
            this.name = line.getProduct().getName();
            this.unit = line.getProduct().getUnit();
        }

        void add(BigDecimal addedQuantity, BigDecimal addedRevenue) {
            quantity = quantity.add(addedQuantity);
            revenue = revenue.add(addedRevenue);
        }

        BigDecimal revenue() {
            return revenue;
        }

        String reference() {
            return reference;
        }

        SalesSummaryDtos.TopProduct toDto(String currency) {
            return new SalesSummaryDtos.TopProduct(currency, productId, reference, name, unit, quantity, revenue);
        }
    }
}
