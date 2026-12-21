package com.greenerp.core.location;

import com.greenerp.core.common.BusinessRuleException;
import com.greenerp.core.common.NotFoundException;
import com.greenerp.core.common.PageResponse;
import com.greenerp.core.product.Product;
import com.greenerp.core.product.ProductRepository;
import com.greenerp.core.stock.Stock;
import com.greenerp.core.stock.StockRepository;
import com.greenerp.core.warehouse.Warehouse;
import com.greenerp.core.warehouse.WarehouseRepository;
import jakarta.persistence.criteria.Predicate;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class PlacementService {

    private static final int MAX_PAGE_SIZE = 100;

    private final ProductRepository productRepository;
    private final WarehouseRepository warehouseRepository;
    private final StockRepository stockRepository;
    private final LocationStockRepository locationStockRepository;
    private final LocationMovementRepository movementRepository;
    private final LocationStockAllocator allocator;

    @Transactional(readOnly = true)
    public List<LocationDtos.PlacementResponse> placements(Long productId, Long warehouseId) {
        List<Stock> stocks = stockRepository.findAll(stockMatching(productId, warehouseId), Sort.by("product.reference", "warehouse.code"));
        List<LocationStock> locationRows = locationStockRepository.findAll(locationMatching(productId, warehouseId), Sort.by("location.code"));
        List<LocationDtos.PlacementResponse> result = new ArrayList<>();
        for (Stock stock : stocks) {
            if (stock.getQuantity().signum() <= 0) {
                continue;
            }
            result.add(placementOf(stock, locationRows));
        }
        return result;
    }

    @Transactional
    public LocationDtos.PlacementResponse move(LocationDtos.MoveRequest request, String user) {
        if (request.fromLocationId() == null && request.toLocationId() == null) {
            throw new BusinessRuleException("Indiquez un emplacement source ou un emplacement destination");
        }
        if (Objects.equals(request.fromLocationId(), request.toLocationId())) {
            throw new BusinessRuleException("L'emplacement source et l'emplacement destination doivent être différents");
        }
        Product product = productRepository.findById(request.productId())
                .orElseThrow(() -> new NotFoundException("Produit introuvable : " + request.productId()));
        Warehouse warehouse = warehouseRepository.findById(request.warehouseId())
                .orElseThrow(() -> new NotFoundException("Entrepôt introuvable : " + request.warehouseId()));
        Stock stock = stockRepository.findForUpdate(product.getId(), warehouse.getId())
                .orElseThrow(() -> new BusinessRuleException(
                        "Aucun stock de « " + product.getReference() + " » dans l'entrepôt « " + warehouse.getCode() + " »"));

        StorageLocation from = request.fromLocationId() == null ? null : allocator.requireInWarehouse(request.fromLocationId(), warehouse);
        StorageLocation to = request.toLocationId() == null ? null : allocator.requireUsable(request.toLocationId(), warehouse);
        BigDecimal available = from == null
                ? stock.getQuantity().subtract(allocator.assignedQuantity(product.getId(), warehouse.getId()))
                : allocator.quantityAt(product.getId(), from.getId());
        if (available.compareTo(request.quantity()) < 0) {
            throw new BusinessRuleException(String.format(
                    "Quantité insuffisante %s pour %s : disponible %s %s, demandé %s %s",
                    from == null ? "hors emplacement (non affecté)" : "à l'emplacement " + from.getCode(),
                    product.getReference(), LocationStockAllocator.plain(available), product.getUnit(),
                    LocationStockAllocator.plain(request.quantity()), product.getUnit()));
        }

        if (from != null) {
            LocationStock source = allocator.decrease(product, from, request.quantity());
            allocator.log(product, from, LocationMovementKind.MOVE_OUT, request.quantity(), source.getQuantity(),
                    null, request.reason(), user);
        }
        if (to != null) {
            LocationStock target = allocator.increase(product, to, request.quantity());
            allocator.log(product, to, LocationMovementKind.MOVE_IN, request.quantity(), target.getQuantity(),
                    null, request.reason(), user);
        }
        List<LocationStock> rows = locationStockRepository.findAll(
                locationMatching(product.getId(), warehouse.getId()), Sort.by("location.code"));
        return placementOf(stock, rows);
    }

    @Transactional(readOnly = true)
    public PageResponse<LocationDtos.LocationMovementResponse> movements(Long productId, Long warehouseId, int page, int size) {
        PageRequest pageable = PageRequest.of(
                Math.max(page, 0), Math.min(Math.max(size, 1), MAX_PAGE_SIZE), Sort.by(Sort.Direction.DESC, "createdAt", "id"));
        Specification<LocationMovement> spec = (root, query, builder) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (productId != null) {
                predicates.add(builder.equal(root.get("product").get("id"), productId));
            }
            if (warehouseId != null) {
                predicates.add(builder.equal(root.get("location").get("warehouse").get("id"), warehouseId));
            }
            return builder.and(predicates.toArray(Predicate[]::new));
        };
        return PageResponse.from(movementRepository.findAll(spec, pageable), LocationDtos.LocationMovementResponse::from);
    }

    private static LocationDtos.PlacementResponse placementOf(Stock stock, List<LocationStock> locationRows) {
        List<LocationDtos.LocationQuantity> locations = locationRows.stream()
                .filter(row -> row.getProduct().getId().equals(stock.getProduct().getId())
                        && row.getLocation().getWarehouse().getId().equals(stock.getWarehouse().getId())
                        && row.getQuantity().signum() > 0)
                .map(row -> new LocationDtos.LocationQuantity(
                        row.getLocation().getId(), row.getLocation().getCode(), row.getLocation().getName(),
                        row.getLocation().isActive(), row.getQuantity()))
                .toList();
        BigDecimal assigned = locations.stream().map(LocationDtos.LocationQuantity::quantity).reduce(BigDecimal.ZERO, BigDecimal::add);
        return new LocationDtos.PlacementResponse(
                stock.getProduct().getId(),
                stock.getProduct().getReference(),
                stock.getProduct().getName(),
                stock.getProduct().getUnit(),
                stock.getWarehouse().getId(),
                stock.getWarehouse().getCode(),
                stock.getQuantity(),
                stock.getQuantity().subtract(assigned),
                locations);
    }

    private static Specification<Stock> stockMatching(Long productId, Long warehouseId) {
        return (root, query, builder) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (productId != null) {
                predicates.add(builder.equal(root.get("product").get("id"), productId));
            }
            if (warehouseId != null) {
                predicates.add(builder.equal(root.get("warehouse").get("id"), warehouseId));
            }
            return builder.and(predicates.toArray(Predicate[]::new));
        };
    }

    private static Specification<LocationStock> locationMatching(Long productId, Long warehouseId) {
        return (root, query, builder) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (productId != null) {
                predicates.add(builder.equal(root.get("product").get("id"), productId));
            }
            if (warehouseId != null) {
                predicates.add(builder.equal(root.get("location").get("warehouse").get("id"), warehouseId));
            }
            return builder.and(predicates.toArray(Predicate[]::new));
        };
    }
}
