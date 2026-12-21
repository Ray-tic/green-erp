package com.greenerp.core.location;

import com.greenerp.core.common.BusinessRuleException;
import com.greenerp.core.common.NotFoundException;
import com.greenerp.core.product.Product;
import com.greenerp.core.stock.StockMovement;
import com.greenerp.core.warehouse.Warehouse;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

// Tient à jour la ventilation par emplacement. Chaque méthode suppose que l'appelant détient déjà le verrou de
// la ligne de stock (produit, entrepôt) dans la même transaction.
@Component
@RequiredArgsConstructor
public class LocationStockAllocator {

    private final StorageLocationRepository locationRepository;
    private final LocationStockRepository locationStockRepository;
    private final LocationMovementRepository movementRepository;

    public StorageLocation requireInWarehouse(Long locationId, Warehouse warehouse) {
        StorageLocation location = locationRepository.findById(locationId)
                .orElseThrow(() -> new NotFoundException("Emplacement introuvable : " + locationId));
        if (!location.getWarehouse().getId().equals(warehouse.getId())) {
            throw new BusinessRuleException("L'emplacement « " + location.getCode() + " » n'appartient pas à l'entrepôt « "
                    + warehouse.getCode() + " »");
        }
        return location;
    }

    public StorageLocation requireUsable(Long locationId, Warehouse warehouse) {
        StorageLocation location = requireInWarehouse(locationId, warehouse);
        if (!location.isActive()) {
            throw new BusinessRuleException("L'emplacement « " + location.getCode() + " » est désactivé");
        }
        return location;
    }

    public BigDecimal assignedQuantity(Long productId, Long warehouseId) {
        return locationStockRepository.assignedQuantity(productId, warehouseId).orElse(BigDecimal.ZERO);
    }

    public BigDecimal quantityAt(Long productId, Long locationId) {
        return locationStockRepository.findByProductIdAndLocationId(productId, locationId)
                .map(LocationStock::getQuantity)
                .orElse(BigDecimal.ZERO);
    }

    // Sans emplacement demandé, la sortie prend d'abord le stock non affecté, puis les emplacements par code
    // croissant : les flux existants (livraison de commande, transfert) n'ont pas à connaître les emplacements.
    public List<LocationPick> planExit(
            Product product, Warehouse warehouse, BigDecimal stockQuantity, BigDecimal quantity, Long locationId) {
        if (locationId != null) {
            StorageLocation location = requireInWarehouse(locationId, warehouse);
            BigDecimal available = quantityAt(product.getId(), location.getId());
            if (available.compareTo(quantity) < 0) {
                throw new BusinessRuleException(String.format(
                        "Stock insuffisant à l'emplacement %s pour %s : disponible %s %s, demandé %s %s",
                        location.getCode(), product.getReference(), plain(available), product.getUnit(),
                        plain(quantity), product.getUnit()));
            }
            return List.of(new LocationPick(location, quantity));
        }
        BigDecimal unassigned = stockQuantity.subtract(assignedQuantity(product.getId(), warehouse.getId()));
        BigDecimal shortfall = quantity.subtract(unassigned.max(BigDecimal.ZERO));
        if (shortfall.signum() <= 0) {
            return List.of();
        }
        List<LocationPick> picks = new ArrayList<>();
        for (LocationStock row : locationStockRepository.findPositive(product.getId(), warehouse.getId())) {
            if (shortfall.signum() <= 0) {
                break;
            }
            BigDecimal taken = row.getQuantity().min(shortfall);
            picks.add(new LocationPick(row.getLocation(), taken));
            shortfall = shortfall.subtract(taken);
        }
        if (shortfall.signum() > 0) {
            throw new BusinessRuleException("Incohérence de stock par emplacement pour " + product.getReference()
                    + " dans l'entrepôt " + warehouse.getCode() + " : réparation nécessaire");
        }
        return picks;
    }

    public void applyExit(Product product, List<LocationPick> picks, StockMovement stockMovement, String user) {
        for (LocationPick pick : picks) {
            LocationStock row = locationStockRepository.findByProductIdAndLocationId(product.getId(), pick.location().getId())
                    .orElseThrow(() -> new BusinessRuleException(
                            "Aucun stock à l'emplacement « " + pick.location().getCode() + " »"));
            row.setQuantity(row.getQuantity().subtract(pick.quantity()));
            log(product, pick.location(), LocationMovementKind.EXIT, pick.quantity(), row.getQuantity(),
                    stockMovement.getId(), stockMovement.getReason(), user);
        }
    }

    public void applyEntry(
            Product product, StorageLocation location, BigDecimal quantity, StockMovement stockMovement, String user) {
        LocationStock row = increase(product, location, quantity);
        log(product, location, LocationMovementKind.ENTRY, quantity, row.getQuantity(),
                stockMovement.getId(), stockMovement.getReason(), user);
    }

    public LocationStock increase(Product product, StorageLocation location, BigDecimal quantity) {
        LocationStock row = locationStockRepository.findByProductIdAndLocationId(product.getId(), location.getId())
                .orElseGet(() -> new LocationStock(product, location, BigDecimal.ZERO));
        row.setQuantity(row.getQuantity().add(quantity));
        return locationStockRepository.save(row);
    }

    public LocationStock decrease(Product product, StorageLocation location, BigDecimal quantity) {
        LocationStock row = locationStockRepository.findByProductIdAndLocationId(product.getId(), location.getId())
                .orElseThrow(() -> new BusinessRuleException("Aucun stock à l'emplacement « " + location.getCode() + " »"));
        row.setQuantity(row.getQuantity().subtract(quantity));
        return row;
    }

    public void log(
            Product product, StorageLocation location, LocationMovementKind kind, BigDecimal quantity,
            BigDecimal balanceAfter, Long stockMovementId, String reason, String user) {
        LocationMovement movement = new LocationMovement();
        movement.setProduct(product);
        movement.setLocation(location);
        movement.setKind(kind);
        movement.setQuantity(quantity);
        movement.setBalanceAfter(balanceAfter);
        movement.setStockMovementId(stockMovementId);
        movement.setReason(reason);
        movement.setPerformedBy(user);
        movementRepository.save(movement);
    }

    static String plain(BigDecimal value) {
        return value.stripTrailingZeros().toPlainString();
    }
}
