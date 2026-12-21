package com.greenerp.core.location;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.greenerp.core.common.BusinessRuleException;
import com.greenerp.core.product.Product;
import com.greenerp.core.product.ProductRepository;
import com.greenerp.core.stock.Stock;
import com.greenerp.core.stock.StockRepository;
import com.greenerp.core.warehouse.Warehouse;
import com.greenerp.core.warehouse.WarehouseRepository;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class PlacementServiceTest {

    @Mock
    private ProductRepository productRepository;
    @Mock
    private WarehouseRepository warehouseRepository;
    @Mock
    private StockRepository stockRepository;
    @Mock
    private LocationStockRepository locationStockRepository;
    @Mock
    private LocationMovementRepository movementRepository;
    @Mock
    private LocationStockAllocator allocator;

    @InjectMocks
    private PlacementService service;

    private final Product product = product();
    private final Warehouse warehouse = warehouse();

    @BeforeEach
    void setUp() {
        org.mockito.Mockito.lenient().when(productRepository.findById(1L)).thenReturn(Optional.of(product));
        org.mockito.Mockito.lenient().when(warehouseRepository.findById(1L)).thenReturn(Optional.of(warehouse));
    }

    @Test
    void movingUnassignedStockIntoALocationIncreasesOnlyTheTarget() {
        StorageLocation target = location(10L, "A-01");
        Stock stock = new Stock(product, warehouse, new BigDecimal("10"));
        when(stockRepository.findForUpdate(1L, 1L)).thenReturn(Optional.of(stock));
        when(allocator.requireUsable(10L, warehouse)).thenReturn(target);
        when(allocator.assignedQuantity(1L, 1L)).thenReturn(new BigDecimal("4"));
        when(allocator.increase(product, target, new BigDecimal("5")))
                .thenReturn(new LocationStock(product, target, new BigDecimal("5")));

        LocationDtos.PlacementResponse response = service.move(
                new LocationDtos.MoveRequest(1L, 1L, null, 10L, new BigDecimal("5"), "Rangement"), "tester");

        verify(allocator).log(any(Product.class), any(StorageLocation.class), any(LocationMovementKind.class), any(BigDecimal.class),
                any(BigDecimal.class), any(), any(), any(String.class));
        verify(allocator, never()).decrease(any(), any(), any());
        assertThat(response.total()).isEqualByComparingTo("10");
    }

    @Test
    void movingBetweenTwoLocationsDecreasesTheSourceAndIncreasesTheTarget() {
        StorageLocation source = location(10L, "A-01");
        StorageLocation target = location(11L, "B-02");
        when(stockRepository.findForUpdate(1L, 1L)).thenReturn(Optional.of(new Stock(product, warehouse, new BigDecimal("10"))));
        when(allocator.requireInWarehouse(10L, warehouse)).thenReturn(source);
        when(allocator.requireUsable(11L, warehouse)).thenReturn(target);
        when(allocator.quantityAt(1L, 10L)).thenReturn(new BigDecimal("6"));
        when(allocator.decrease(product, source, new BigDecimal("2"))).thenReturn(new LocationStock(product, source, new BigDecimal("4")));
        when(allocator.increase(product, target, new BigDecimal("2"))).thenReturn(new LocationStock(product, target, new BigDecimal("2")));

        service.move(new LocationDtos.MoveRequest(1L, 1L, 10L, 11L, new BigDecimal("2"), null), "tester");

        verify(allocator).decrease(product, source, new BigDecimal("2"));
        verify(allocator).increase(product, target, new BigDecimal("2"));
        verify(allocator, org.mockito.Mockito.times(2)).log(any(Product.class), any(StorageLocation.class),
                any(LocationMovementKind.class), any(BigDecimal.class), any(BigDecimal.class), any(), any(), any(String.class));
    }

    @Test
    void movingMoreThanTheUnassignedStockIsRejected() {
        StorageLocation target = location(10L, "A-01");
        when(stockRepository.findForUpdate(1L, 1L)).thenReturn(Optional.of(new Stock(product, warehouse, new BigDecimal("10"))));
        when(allocator.requireUsable(10L, warehouse)).thenReturn(target);
        when(allocator.assignedQuantity(1L, 1L)).thenReturn(new BigDecimal("8"));

        assertThatThrownBy(() -> service.move(
                        new LocationDtos.MoveRequest(1L, 1L, null, 10L, new BigDecimal("5"), null), "tester"))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("non affecté");
        verify(allocator, never()).increase(any(), any(), any());
    }

    @Test
    void sourceAndTargetMustDiffer() {
        assertThatThrownBy(() -> service.move(
                        new LocationDtos.MoveRequest(1L, 1L, 10L, 10L, new BigDecimal("1"), null), "tester"))
                .isInstanceOf(BusinessRuleException.class);
        assertThatThrownBy(() -> service.move(
                        new LocationDtos.MoveRequest(1L, 1L, null, null, new BigDecimal("1"), null), "tester"))
                .isInstanceOf(BusinessRuleException.class);
    }

    @Test
    void movingStockThatDoesNotExistIsRejected() {
        when(stockRepository.findForUpdate(1L, 1L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.move(
                        new LocationDtos.MoveRequest(1L, 1L, null, 10L, new BigDecimal("1"), null), "tester"))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("Aucun stock");
    }

    @Test
    void placementShowsTheUnassignedRemainder() {
        StorageLocation location = location(10L, "A-01");
        Stock stock = new Stock(product, warehouse, new BigDecimal("10"));
        when(stockRepository.findAll(any(org.springframework.data.jpa.domain.Specification.class), any(org.springframework.data.domain.Sort.class)))
                .thenReturn(List.of(stock));
        when(locationStockRepository.findAll(any(org.springframework.data.jpa.domain.Specification.class), any(org.springframework.data.domain.Sort.class)))
                .thenReturn(List.of(new LocationStock(product, location, new BigDecimal("6"))));

        List<LocationDtos.PlacementResponse> placements = service.placements(1L, 1L);

        assertThat(placements).hasSize(1);
        assertThat(placements.get(0).unassigned()).isEqualByComparingTo("4");
        assertThat(placements.get(0).locations()).extracting(LocationDtos.LocationQuantity::locationCode).containsExactly("A-01");
    }

    private Warehouse warehouse() {
        Warehouse value = new Warehouse();
        value.setId(1L);
        value.setCode("WH-1");
        value.setName("Entrepôt 1");
        return value;
    }

    private Product product() {
        Product value = new Product();
        value.setId(1L);
        value.setReference("P-001");
        value.setName("Palette");
        value.setUnit("pcs");
        return value;
    }

    private StorageLocation location(Long id, String code) {
        StorageLocation location = new StorageLocation();
        location.setId(id);
        location.setCode(code);
        location.setName("Emplacement " + code);
        location.setWarehouse(warehouse);
        return location;
    }
}
