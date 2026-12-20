package com.greenerp.core.invoice;

import com.greenerp.core.common.BusinessRuleException;
import com.greenerp.core.common.NotFoundException;
import com.greenerp.core.common.PageResponse;
import com.greenerp.core.order.CustomerOrder;
import com.greenerp.core.order.CustomerOrderRepository;
import com.greenerp.core.order.OrderLine;
import com.greenerp.core.order.OrderStatus;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class InvoiceService {

    static final int DEFAULT_PAYMENT_TERMS_DAYS = 30;

    private static final int MAX_PAGE_SIZE = 100;

    private final InvoiceRepository invoiceRepository;
    private final CustomerOrderRepository orderRepository;

    @Transactional(readOnly = true)
    public PageResponse<InvoiceDtos.Response> list(InvoiceStatus status, int page, int size) {
        Pageable pageable = PageRequest.of(
                Math.max(page, 0), Math.min(Math.max(size, 1), MAX_PAGE_SIZE), Sort.by(Sort.Direction.DESC, "id"));
        Page<Invoice> invoices =
                status == null ? invoiceRepository.findAll(pageable) : invoiceRepository.findByStatus(status, pageable);
        return PageResponse.from(invoices, InvoiceDtos.Response::from);
    }

    @Transactional(readOnly = true)
    public InvoiceDtos.Response get(Long id) {
        return InvoiceDtos.Response.from(find(id));
    }

    // Verrouiller la commande sérialise deux demandes de facturation simultanées : la seconde retrouve la facture
    // créée par la première au lieu d'en créer une autre.
    @Transactional
    public InvoiceDtos.Issued issue(InvoiceDtos.IssueRequest request, String user) {
        CustomerOrder order = orderRepository.findForUpdate(request.orderId())
                .orElseThrow(() -> new NotFoundException("Commande introuvable : " + request.orderId()));
        if (order.getStatus() != OrderStatus.DELIVERED) {
            throw new BusinessRuleException(String.format(
                    "Seule une commande livrée peut être facturée : %s est %s", order.getNumber(), order.getStatus().label()));
        }
        var existing = invoiceRepository.findByOrderIdAndStatusNot(order.getId(), InvoiceStatus.CANCELLED);
        if (existing.isPresent()) {
            return new InvoiceDtos.Issued(InvoiceDtos.Response.from(existing.get()), false);
        }

        int paymentTermsDays = request.paymentTermsDays() == null ? DEFAULT_PAYMENT_TERMS_DAYS : request.paymentTermsDays();
        LocalDate issuedOn = LocalDate.now(ZoneOffset.UTC);

        Invoice invoice = new Invoice();
        invoice.setNumber(String.format("FAC-%06d", invoiceRepository.nextNumber()));
        invoice.setOrder(order);
        invoice.setCustomer(order.getCustomer());
        invoice.setCustomerName(order.getCustomer().getName());
        invoice.setStatus(InvoiceStatus.ISSUED);
        invoice.setCurrency(order.getCurrency());
        invoice.setTotalAmount(order.getTotalAmount());
        invoice.setIssuedOn(issuedOn);
        invoice.setDueOn(issuedOn.plusDays(paymentTermsDays));
        invoice.setCreatedBy(user);
        for (OrderLine line : order.getLines()) {
            invoice.getLines().add(snapshotOf(invoice, line));
        }
        return new InvoiceDtos.Issued(InvoiceDtos.Response.from(invoiceRepository.save(invoice)), true);
    }

    // Rejouer l'enregistrement d'un paiement déjà enregistré renvoie la facture sans modifier la date de paiement.
    @Transactional
    public InvoiceDtos.Response markPaid(Long id) {
        Invoice invoice = lock(id);
        if (invoice.getStatus() == InvoiceStatus.PAID) {
            return InvoiceDtos.Response.from(invoice);
        }
        requireTransition(invoice, InvoiceStatus.PAID);
        invoice.setStatus(InvoiceStatus.PAID);
        invoice.setPaidAt(now());
        return InvoiceDtos.Response.from(invoice);
    }

    @Transactional
    public InvoiceDtos.Response cancel(Long id) {
        Invoice invoice = lock(id);
        requireTransition(invoice, InvoiceStatus.CANCELLED);
        invoice.setStatus(InvoiceStatus.CANCELLED);
        invoice.setCancelledAt(now());
        return InvoiceDtos.Response.from(invoice);
    }

    // PostgreSQL conserve les microsecondes : sans troncature, la réponse initiale (nanosecondes) et un rejeu
    // (valeur relue en base) afficheraient deux dates différentes pour le même événement.
    private static Instant now() {
        return Instant.now().truncatedTo(ChronoUnit.MICROS);
    }

    private static InvoiceLine snapshotOf(Invoice invoice, OrderLine orderLine) {
        InvoiceLine line = new InvoiceLine();
        line.setInvoice(invoice);
        line.setProductReference(orderLine.getProduct().getReference());
        line.setProductName(orderLine.getProduct().getName());
        line.setUnit(orderLine.getProduct().getUnit());
        line.setQuantity(orderLine.getQuantity());
        line.setUnitPrice(orderLine.getUnitPrice());
        line.setLineTotal(orderLine.lineTotal());
        return line;
    }

    private Invoice find(Long id) {
        return invoiceRepository.findById(id).orElseThrow(() -> new NotFoundException("Facture introuvable : " + id));
    }

    private Invoice lock(Long id) {
        return invoiceRepository.findForUpdate(id).orElseThrow(() -> new NotFoundException("Facture introuvable : " + id));
    }

    private static void requireTransition(Invoice invoice, InvoiceStatus next) {
        if (!invoice.getStatus().canTransitionTo(next)) {
            throw new BusinessRuleException(String.format("La facture %s est %s : elle ne peut pas passer à « %s »",
                    invoice.getNumber(), invoice.getStatus().label(), next.label()));
        }
    }
}
