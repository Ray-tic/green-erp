package com.greenerp.core.location;

import com.greenerp.core.common.BusinessRuleException;
import com.greenerp.core.common.ConflictException;
import com.greenerp.core.common.NotFoundException;
import com.greenerp.core.warehouse.Warehouse;
import com.greenerp.core.warehouse.WarehouseRepository;
import java.math.BigDecimal;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class LocationService {

    private final StorageLocationRepository locationRepository;
    private final LocationStockRepository locationStockRepository;
    private final WarehouseRepository warehouseRepository;

    @Transactional(readOnly = true)
    public List<LocationDtos.Response> list(Long warehouseId) {
        findWarehouse(warehouseId);
        return locationRepository.findByWarehouseIdOrderByCodeAsc(warehouseId).stream()
                .map(LocationDtos.Response::from)
                .toList();
    }

    @Transactional
    public LocationDtos.Response create(Long warehouseId, LocationDtos.Request request) {
        Warehouse warehouse = findWarehouse(warehouseId);
        if (!warehouse.isActive()) {
            throw new BusinessRuleException("L'entrepôt « " + warehouse.getCode() + " » est désactivé");
        }
        String code = request.code().trim();
        if (locationRepository.existsByWarehouseIdAndCodeIgnoreCase(warehouseId, code)) {
            throw new ConflictException("L'emplacement « " + code + " » existe déjà dans l'entrepôt « " + warehouse.getCode() + " »");
        }
        StorageLocation location = new StorageLocation();
        location.setWarehouse(warehouse);
        apply(location, request);
        return LocationDtos.Response.from(locationRepository.save(location));
    }

    @Transactional
    public LocationDtos.Response update(Long id, LocationDtos.Request request) {
        StorageLocation location = find(id);
        String code = request.code().trim();
        if (locationRepository.existsByWarehouseIdAndCodeIgnoreCaseAndIdNot(location.getWarehouse().getId(), code, id)) {
            throw new ConflictException("L'emplacement « " + code + " » existe déjà dans cet entrepôt");
        }
        apply(location, request);
        return LocationDtos.Response.from(location);
    }

    @Transactional
    public LocationDtos.Response deactivate(Long id) {
        StorageLocation location = find(id);
        if (locationStockRepository.existsByLocationIdAndQuantityGreaterThan(id, BigDecimal.ZERO)) {
            throw new BusinessRuleException(
                    "Impossible de désactiver l'emplacement « " + location.getCode() + " » : il contient encore du stock");
        }
        location.setActive(false);
        return LocationDtos.Response.from(location);
    }

    private StorageLocation find(Long id) {
        return locationRepository.findById(id).orElseThrow(() -> new NotFoundException("Emplacement introuvable : " + id));
    }

    private Warehouse findWarehouse(Long id) {
        return warehouseRepository.findById(id).orElseThrow(() -> new NotFoundException("Entrepôt introuvable : " + id));
    }

    private static void apply(StorageLocation location, LocationDtos.Request request) {
        location.setCode(request.code().trim());
        location.setName(request.name().trim());
        location.setDescription(request.description() == null || request.description().isBlank() ? null : request.description().trim());
    }
}
