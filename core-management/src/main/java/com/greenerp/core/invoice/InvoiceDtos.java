package com.greenerp.core.invoice;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;

public final class InvoiceDtos {

    private InvoiceDtos() {
    }

    public record IssueRequest(
            @NotNull(message = "La commande est obligatoire") Long orderId,
            @Min(value = 0, message = "Le délai de paiement ne peut pas être négatif")
            @Max(value = 365, message = "Le délai de paiement ne peut pas dépasser 365 jours")
            Integer paymentTermsDays) {
    }

    public record LineResponse(
            Long id,
            String productReference,
            String productName,
            String unit,
            BigDecimal quantity,
            BigDecimal unitPrice,
            BigDecimal lineTotal) {

        public static LineResponse from(InvoiceLine line) {
            return new LineResponse(
                    line.getId(),
                    line.getProductReference(),
                    line.getProductName(),
                    line.getUnit(),
                    line.getQuantity(),
                    line.getUnitPrice(),
                    line.getLineTotal());
        }
    }

    public record Response(
            Long id,
            String number,
            Long orderId,
            String orderNumber,
            Long customerId,
            String customerName,
            InvoiceStatus status,
            boolean overdue,
            String currency,
            BigDecimal totalAmount,
            LocalDate issuedOn,
            LocalDate dueOn,
            Instant paidAt,
            Instant cancelledAt,
            String createdBy,
            List<LineResponse> lines) {

        public static Response from(Invoice invoice) {
            return new Response(
                    invoice.getId(),
                    invoice.getNumber(),
                    invoice.getOrder().getId(),
                    invoice.getOrder().getNumber(),
                    invoice.getCustomer().getId(),
                    invoice.getCustomerName(),
                    invoice.getStatus(),
                    invoice.isOverdue(LocalDate.now(ZoneOffset.UTC)),
                    invoice.getCurrency(),
                    invoice.getTotalAmount(),
                    invoice.getIssuedOn(),
                    invoice.getDueOn(),
                    invoice.getPaidAt(),
                    invoice.getCancelledAt(),
                    invoice.getCreatedBy(),
                    invoice.getLines().stream().map(LineResponse::from).toList());
        }
    }

    public record Issued(Response invoice, boolean created) {
    }
}
