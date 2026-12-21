package com.greenerp.core.order;

import com.greenerp.core.common.BusinessRuleException;
import com.greenerp.core.common.NotFoundException;
import com.greenerp.core.common.PageResponse;
import com.greenerp.core.customer.Customer;
import com.greenerp.core.customer.CustomerRepository;
import com.greenerp.core.product.Product;
import com.greenerp.core.product.ProductRepository;
import com.greenerp.core.stock.StockDtos;
import com.greenerp.core.stock.StockService;
import com.greenerp.core.warehouse.Warehouse;
import com.greenerp.core.warehouse.WarehouseRepository;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class OrderService {

    static final String EXIT_REFERENCE_PREFIX = "ORDER-";

    private static final String DEFAULT_CURRENCY = "EUR";
    private static final int MAX_PAGE_SIZE = 100;

    private final CustomerOrderRepository orderRepository;
    private final CustomerRepository customerRepository;
    private final WarehouseRepository warehouseRepository;
    private final ProductRepository productRepository;
    private final StockService stockService;

    @Transactional(readOnly = true)
    public PageResponse<OrderDtos.Response> list(OrderStatus status, int page, int size) {
        Pageable pageable = PageRequest.of(
                Math.max(page, 0), Math.min(Math.max(size, 1), MAX_PAGE_SIZE), Sort.by(Sort.Direction.DESC, "id"));
        Page<CustomerOrder> orders =
                status == null ? orderRepository.findAll(pageable) : orderRepository.findByStatus(status, pageable);
        return PageResponse.from(orders, OrderDtos.Response::from);
    }

    @Transactional(readOnly = true)
    public OrderDtos.Response get(Long id) {
        return OrderDtos.Response.from(find(id));
    }

    @Transactional
    public OrderDtos.Response create(OrderDtos.Request request, String user) {
        CustomerOrder order = new CustomerOrder();
        order.setNumber(String.format("CMD-%06d", orderRepository.nextNumber()));
        order.setCreatedBy(user);
        order.setStatus(OrderStatus.DRAFT);
        apply(order, request);
        return OrderDtos.Response.from(orderRepository.save(order));
    }

    @Transactional
    public OrderDtos.Response update(Long id, OrderDtos.Request request) {
        CustomerOrder order = lock(id);
        if (order.getStatus() != OrderStatus.DRAFT) {
            throw new BusinessRuleException("Seule une commande en brouillon peut être modifiée : "
                    + order.getNumber() + " est " + order.getStatus().label());
        }
        apply(order, request);
        return OrderDtos.Response.from(order);
    }

    @Transactional
    public OrderDtos.Response confirm(Long id) {
        CustomerOrder order = lock(id);
        requireTransition(order, OrderStatus.CONFIRMED);
        requireActive(order.getCustomer());
        requireActive(order.getWarehouse());
        order.getLines().forEach(line -> requireActive(line.getProduct()));
        order.setStatus(OrderStatus.CONFIRMED);
        order.setConfirmedAt(now());
        return OrderDtos.Response.from(order);
    }

    // Rejouer la livraison d'une commande déjà livrée renvoie son état sans toucher au stock. La référence
    // externe ORDER-<numéro> protège en plus chaque sortie de stock contre un double enregistrement.
    @Transactional
    public OrderDtos.Response deliver(Long id, String user) {
        CustomerOrder order = lock(id);
        if (order.getStatus() == OrderStatus.DELIVERED) {
            return OrderDtos.Response.from(order);
        }
        requireTransition(order, OrderStatus.DELIVERED);

        String reference = EXIT_REFERENCE_PREFIX + order.getNumber();
        String reason = "Livraison de la commande " + order.getNumber();
        // Ordre fixe des produits : deux livraisons simultanées ne peuvent pas se bloquer mutuellement.
        List<OrderLine> orderedLines = new ArrayList<>(order.getLines());
        orderedLines.sort(Comparator.comparing(line -> line.getProduct().getId()));
        for (OrderLine line : orderedLines) {
            stockService.recordExit(new StockDtos.ExitRequest(
                    line.getProduct().getId(), order.getWarehouse().getId(), line.getQuantity(), reason, reference, null), user);
        }
        order.setStatus(OrderStatus.DELIVERED);
        order.setDeliveredAt(now());
        return OrderDtos.Response.from(order);
    }

    @Transactional
    public OrderDtos.Response cancel(Long id) {
        CustomerOrder order = lock(id);
        requireTransition(order, OrderStatus.CANCELLED);
        order.setStatus(OrderStatus.CANCELLED);
        order.setCancelledAt(now());
        return OrderDtos.Response.from(order);
    }

    // PostgreSQL conserve les microsecondes : sans troncature, la réponse initiale (nanosecondes) et un rejeu
    // (valeur relue en base) afficheraient deux dates différentes pour le même événement.
    private static Instant now() {
        return Instant.now().truncatedTo(ChronoUnit.MICROS);
    }

    private CustomerOrder find(Long id) {
        return orderRepository.findById(id).orElseThrow(() -> new NotFoundException("Commande introuvable : " + id));
    }

    private CustomerOrder lock(Long id) {
        return orderRepository.findForUpdate(id)
                .orElseThrow(() -> new NotFoundException("Commande introuvable : " + id));
    }

    private void requireTransition(CustomerOrder order, OrderStatus next) {
        if (!order.getStatus().canTransitionTo(next)) {
            throw new BusinessRuleException(String.format("La commande %s est %s : elle ne peut pas passer à « %s »",
                    order.getNumber(), order.getStatus().label(), next.label()));
        }
    }

    private void apply(CustomerOrder order, OrderDtos.Request request) {
        Customer customer = customerRepository.findById(request.customerId())
                .orElseThrow(() -> new NotFoundException("Client introuvable : " + request.customerId()));
        Warehouse warehouse = warehouseRepository.findById(request.warehouseId())
                .orElseThrow(() -> new NotFoundException("Entrepôt introuvable : " + request.warehouseId()));
        requireActive(customer);
        requireActive(warehouse);

        order.setCustomer(customer);
        order.setWarehouse(warehouse);
        order.setCurrency(request.currency() == null ? DEFAULT_CURRENCY : request.currency().toUpperCase(Locale.ROOT));
        order.setNotes(request.notes() == null || request.notes().isBlank() ? null : request.notes().trim());
        order.syncLines(draftsFrom(request.lines()));
    }

    private List<OrderLineDraft> draftsFrom(List<OrderDtos.LineRequest> lines) {
        Set<Long> seen = new HashSet<>();
        List<OrderLineDraft> drafts = new ArrayList<>();
        for (OrderDtos.LineRequest line : lines) {
            Product product = productRepository.findById(line.productId())
                    .orElseThrow(() -> new NotFoundException("Produit introuvable : " + line.productId()));
            requireActive(product);
            if (!seen.add(product.getId())) {
                throw new BusinessRuleException(
                        "Le produit « " + product.getReference() + " » apparaît plusieurs fois : regroupez les quantités sur une seule ligne");
            }
            drafts.add(new OrderLineDraft(product, line.quantity(), line.unitPrice()));
        }
        return drafts;
    }

    private static void requireActive(Customer customer) {
        if (!customer.isActive()) {
            throw new BusinessRuleException("Le client « " + customer.getCode() + " » est désactivé");
        }
    }

    private static void requireActive(Warehouse warehouse) {
        if (!warehouse.isActive()) {
            throw new BusinessRuleException("L'entrepôt « " + warehouse.getCode() + " » est désactivé");
        }
    }

    private static void requireActive(Product product) {
        if (!product.isActive()) {
            throw new BusinessRuleException("Le produit « " + product.getReference() + " » est désactivé");
        }
    }
}
