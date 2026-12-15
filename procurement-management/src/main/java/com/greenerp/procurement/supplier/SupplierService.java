package com.greenerp.procurement.supplier;

import com.greenerp.procurement.common.BusinessRuleException;
import com.greenerp.procurement.common.ConflictException;
import com.greenerp.procurement.common.NotFoundException;
import com.greenerp.procurement.order.OrderStatus;
import com.greenerp.procurement.order.PurchaseOrderRepository;
import java.util.List;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SupplierService {

    private static final Set<OrderStatus> OPEN_ORDER_STATUSES =
            Set.of(OrderStatus.CREATED, OrderStatus.SENT, OrderStatus.PARTIALLY_RECEIVED);

    private final SupplierRepository supplierRepository;
    private final PurchaseOrderRepository orderRepository;

    public SupplierService(SupplierRepository supplierRepository, PurchaseOrderRepository orderRepository) {
        this.supplierRepository = supplierRepository;
        this.orderRepository = orderRepository;
    }

    @Transactional(readOnly = true)
    public List<SupplierDtos.Response> list() {
        return supplierRepository.findAllByOrderByNameAsc().stream().map(SupplierDtos.Response::from).toList();
    }

    @Transactional(readOnly = true)
    public SupplierDtos.Response get(Long id) {
        return SupplierDtos.Response.from(find(id));
    }

    @Transactional
    public SupplierDtos.Response create(SupplierDtos.Request request) {
        if (supplierRepository.existsByNameIgnoreCase(request.name())) {
            throw new ConflictException("Un fournisseur nommé « " + request.name() + " » existe déjà");
        }
        Supplier supplier = new Supplier();
        apply(supplier, request);
        return SupplierDtos.Response.from(supplierRepository.save(supplier));
    }

    @Transactional
    public SupplierDtos.Response update(Long id, SupplierDtos.Request request) {
        Supplier supplier = find(id);
        if (supplierRepository.existsByNameIgnoreCaseAndIdNot(request.name(), id)) {
            throw new ConflictException("Un fournisseur nommé « " + request.name() + " » existe déjà");
        }
        apply(supplier, request);
        return SupplierDtos.Response.from(supplier);
    }

    @Transactional
    public SupplierDtos.Response deactivate(Long id) {
        Supplier supplier = find(id);
        if (orderRepository.existsBySupplierIdAndStatusIn(id, OPEN_ORDER_STATUSES)) {
            throw new BusinessRuleException("Impossible de désactiver un fournisseur qui a des commandes en cours");
        }
        supplier.setActive(false);
        return SupplierDtos.Response.from(supplier);
    }

    private Supplier find(Long id) {
        return supplierRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Fournisseur introuvable : " + id));
    }

    private void apply(Supplier supplier, SupplierDtos.Request request) {
        supplier.setName(request.name().trim());
        supplier.setEmail(request.email());
        supplier.setPhone(request.phone());
        supplier.setCountry(request.country().trim());
        supplier.setAddress(request.address());
    }
}
