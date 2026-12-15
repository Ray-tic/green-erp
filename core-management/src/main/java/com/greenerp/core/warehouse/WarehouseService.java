package com.greenerp.core.warehouse;

import com.greenerp.core.common.BusinessRuleException;
import com.greenerp.core.common.ConflictException;
import com.greenerp.core.common.NotFoundException;
import com.greenerp.core.stock.StockRepository;
import java.math.BigDecimal;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class WarehouseService {

    private final WarehouseRepository warehouseRepository;
    private final StockRepository stockRepository;

    @Transactional(readOnly = true)
    public List<WarehouseDtos.Response> list() {
        return warehouseRepository.findAllByOrderByCodeAsc().stream().map(WarehouseDtos.Response::from).toList();
    }

    @Transactional(readOnly = true)
    public WarehouseDtos.Response get(Long id) {
        return WarehouseDtos.Response.from(find(id));
    }

    @Transactional
    public WarehouseDtos.Response create(WarehouseDtos.Request request) {
        if (warehouseRepository.existsByCodeIgnoreCase(request.code())) {
            throw new ConflictException("Un entrepôt avec le code « " + request.code() + " » existe déjà");
        }
        Warehouse warehouse = new Warehouse();
        apply(warehouse, request);
        return WarehouseDtos.Response.from(warehouseRepository.save(warehouse));
    }

    @Transactional
    public WarehouseDtos.Response update(Long id, WarehouseDtos.Request request) {
        Warehouse warehouse = find(id);
        if (warehouseRepository.existsByCodeIgnoreCaseAndIdNot(request.code(), id)) {
            throw new ConflictException("Un entrepôt avec le code « " + request.code() + " » existe déjà");
        }
        apply(warehouse, request);
        return WarehouseDtos.Response.from(warehouse);
    }

    @Transactional
    public WarehouseDtos.Response deactivate(Long id) {
        Warehouse warehouse = find(id);
        if (stockRepository.existsByWarehouseIdAndQuantityGreaterThan(id, BigDecimal.ZERO)) {
            throw new BusinessRuleException("Impossible de désactiver un entrepôt qui contient encore du stock");
        }
        warehouse.setActive(false);
        return WarehouseDtos.Response.from(warehouse);
    }

    private Warehouse find(Long id) {
        return warehouseRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Entrepôt introuvable : " + id));
    }

    private void apply(Warehouse warehouse, WarehouseDtos.Request request) {
        warehouse.setCode(request.code().trim());
        warehouse.setName(request.name().trim());
        warehouse.setAddress(request.address());
    }
}
