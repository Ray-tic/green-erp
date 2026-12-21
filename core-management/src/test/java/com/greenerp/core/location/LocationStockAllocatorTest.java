package com.greenerp.core.location;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.greenerp.core.common.BusinessRuleException;
import com.greenerp.core.product.Product;
import com.greenerp.core.stock.StockMovement;
import com.greenerp.core.warehouse.Warehouse;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class LocationStockAllocatorTest {

    @Mock
    private StorageLocationRepository locationRepository;
    @Mock
    private LocationStockRepository locationStockRepository;
    @Mock
    private LocationMovementRepository movementRepository;

    @InjectMocks
    private LocationStockAllocator allocator;

    private final Product product = product();
    private final Warehouse warehouse = warehouse(1L, "WH-1");

    @Test
    void exitTakesTheUnassignedStockFirstAndPicksNoLocation() {
        when(locationStockRepository.assignedQuantity(1L, 1L)).thenReturn(Optional.of(new BigDecimal("4")));

        List<LocationPick> picks = allocator.planExit(product, warehouse, new BigDecimal("10"), new BigDecimal("5"), null);

        assertThat(picks).isEmpty();
        verify(locationStockRepository, never()).findPositive(any(), any());
    }

    @Test
    void exitBeyondTheUnassignedStockPicksLocationsByAscendingCode() {
        StorageLocation first = location(10L, "A-01", warehouse);
        StorageLocation second = location(11L, "B-02", warehouse);
        when(locationStockRepository.assignedQuantity(1L, 1L)).thenReturn(Optional.of(new BigDecimal("8")));
        when(locationStockRepository.findPositive(1L, 1L)).thenReturn(List.of(
                new LocationStock(product, first, new BigDecimal("3")), new LocationStock(product, second, new BigDecimal("5"))));

        List<LocationPick> picks = allocator.planExit(product, warehouse, new BigDecimal("10"), new BigDecimal("6"), null);

        assertThat(picks).extracting(pick -> pick.location().getCode()).containsExactly("A-01", "B-02");
        assertThat(picks).extracting(LocationPick::quantity).containsExactly(new BigDecimal("3"), new BigDecimal("1"));
    }

    @Test
    void exitFromAGivenLocationRequiresEnoughStockThere() {
        StorageLocation location = location(10L, "A-01", warehouse);
        when(locationRepository.findById(10L)).thenReturn(Optional.of(location));
        when(locationStockRepository.findByProductIdAndLocationId(1L, 10L))
                .thenReturn(Optional.of(new LocationStock(product, location, new BigDecimal("2"))));

        assertThatThrownBy(() -> allocator.planExit(product, warehouse, new BigDecimal("10"), new BigDecimal("3"), 10L))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("Stock insuffisant à l'emplacement A-01");
    }

    @Test
    void locationOfAnotherWarehouseIsRejected() {
        StorageLocation foreign = location(20L, "Z-01", warehouse(2L, "WH-2"));
        when(locationRepository.findById(20L)).thenReturn(Optional.of(foreign));

        assertThatThrownBy(() -> allocator.requireUsable(20L, warehouse))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("n'appartient pas");
    }

    @Test
    void inactiveLocationCannotReceiveStock() {
        StorageLocation inactive = location(10L, "A-01", warehouse);
        inactive.setActive(false);
        when(locationRepository.findById(10L)).thenReturn(Optional.of(inactive));

        assertThatThrownBy(() -> allocator.requireUsable(10L, warehouse))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("désactivé");
    }

    @Test
    void inconsistentLocationStockIsReportedInsteadOfBeingIgnored() {
        when(locationStockRepository.assignedQuantity(1L, 1L)).thenReturn(Optional.of(new BigDecimal("2")));
        when(locationStockRepository.findPositive(1L, 1L)).thenReturn(List.of());

        assertThatThrownBy(() -> allocator.planExit(product, warehouse, new BigDecimal("5"), new BigDecimal("5"), null))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("Incohérence");
    }

    @Test
    void appliedExitDecreasesTheLocationAndLogsItWithTheStockMovement() {
        StorageLocation location = location(10L, "A-01", warehouse);
        LocationStock row = new LocationStock(product, location, new BigDecimal("5"));
        when(locationStockRepository.findByProductIdAndLocationId(1L, 10L)).thenReturn(Optional.of(row));
        StockMovement stockMovement = new StockMovement();
        stockMovement.setId(77L);
        stockMovement.setReason("Livraison");

        allocator.applyExit(product, List.of(new LocationPick(location, new BigDecimal("2"))), stockMovement, "tester");

        assertThat(row.getQuantity()).isEqualByComparingTo("3");
        ArgumentCaptor<LocationMovement> logged = ArgumentCaptor.forClass(LocationMovement.class);
        verify(movementRepository).save(logged.capture());
        assertThat(logged.getValue().getKind()).isEqualTo(LocationMovementKind.EXIT);
        assertThat(logged.getValue().getBalanceAfter()).isEqualByComparingTo("3");
        assertThat(logged.getValue().getStockMovementId()).isEqualTo(77L);
    }

    @Test
    void appliedEntryCreatesTheLocationRowAndLogsIt() {
        StorageLocation location = location(10L, "A-01", warehouse);
        when(locationStockRepository.findByProductIdAndLocationId(1L, 10L)).thenReturn(Optional.empty());
        when(locationStockRepository.save(any(LocationStock.class))).thenAnswer(call -> call.getArgument(0));
        StockMovement stockMovement = new StockMovement();
        stockMovement.setId(78L);

        allocator.applyEntry(product, location, new BigDecimal("4"), stockMovement, "tester");

        ArgumentCaptor<LocationMovement> logged = ArgumentCaptor.forClass(LocationMovement.class);
        verify(movementRepository).save(logged.capture());
        assertThat(logged.getValue().getKind()).isEqualTo(LocationMovementKind.ENTRY);
        assertThat(logged.getValue().getBalanceAfter()).isEqualByComparingTo("4");
    }

    private static Product product() {
        Product product = new Product();
        product.setId(1L);
        product.setReference("P-001");
        product.setName("Palette");
        product.setUnit("pcs");
        return product;
    }

    private static Warehouse warehouse(Long id, String code) {
        Warehouse warehouse = new Warehouse();
        warehouse.setId(id);
        warehouse.setCode(code);
        warehouse.setName("Entrepôt " + code);
        return warehouse;
    }

    private static StorageLocation location(Long id, String code, Warehouse warehouse) {
        StorageLocation location = new StorageLocation();
        location.setId(id);
        location.setCode(code);
        location.setName("Emplacement " + code);
        location.setWarehouse(warehouse);
        return location;
    }
}
