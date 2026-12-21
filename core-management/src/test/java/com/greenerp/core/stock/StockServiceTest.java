package com.greenerp.core.stock;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.greenerp.core.common.BusinessRuleException;
import com.greenerp.core.event.LowStockDetected;
import com.greenerp.core.location.LocationPick;
import com.greenerp.core.location.LocationStockAllocator;
import com.greenerp.core.location.StorageLocation;
import com.greenerp.core.product.Product;
import com.greenerp.core.product.ProductRepository;
import com.greenerp.core.warehouse.Warehouse;
import com.greenerp.core.warehouse.WarehouseRepository;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

@ExtendWith(MockitoExtension.class)
class StockServiceTest {

    @Mock
    private ProductRepository productRepository;
    @Mock
    private WarehouseRepository warehouseRepository;
    @Mock
    private StockRepository stockRepository;
    @Mock
    private StockMovementRepository movementRepository;
    @Mock
    private ApplicationEventPublisher eventPublisher;
    @Mock
    private LocationStockAllocator locationAllocator;

    @InjectMocks
    private StockService stockService;

    @Test
    void exitIsRejectedWhenStockIsInsufficient() {
        Product product = productWithThreshold("10");
        Warehouse warehouse = activeWarehouse();
        givenProductAndWarehouse(product, warehouse);
        when(stockRepository.findForUpdate(1L, 1L))
                .thenReturn(Optional.of(new Stock(product, warehouse, new BigDecimal("5"))));

        assertThatThrownBy(() -> stockService.recordExit(exitOf("8"), "tester"))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("Stock insuffisant");
        verify(movementRepository, never()).save(any(StockMovement.class));
    }

    @Test
    void exitCrossingThresholdPublishesLowStockEvent() {
        Product product = productWithThreshold("10");
        Warehouse warehouse = activeWarehouse();
        givenProductAndWarehouse(product, warehouse);
        when(stockRepository.findForUpdate(1L, 1L))
                .thenReturn(Optional.of(new Stock(product, warehouse, new BigDecimal("12"))));
        when(stockRepository.sumQuantity(1L)).thenReturn(Optional.of(new BigDecimal("12")));
        when(movementRepository.save(any(StockMovement.class))).thenAnswer(call -> call.getArgument(0));

        stockService.recordExit(exitOf("5"), "tester");

        ArgumentCaptor<LowStockDetected> captor = ArgumentCaptor.forClass(LowStockDetected.class);
        verify(eventPublisher).publishEvent(captor.capture());
        assertThat(captor.getValue().productReference()).isEqualTo("P-001");
        assertThat(captor.getValue().currentQuantity()).isEqualByComparingTo("7");
        assertThat(captor.getValue().minimumThreshold()).isEqualByComparingTo("10");
    }

    @Test
    void exitWhileAlreadyBelowThresholdDoesNotPublishAgain() {
        Product product = productWithThreshold("10");
        Warehouse warehouse = activeWarehouse();
        givenProductAndWarehouse(product, warehouse);
        when(stockRepository.findForUpdate(1L, 1L))
                .thenReturn(Optional.of(new Stock(product, warehouse, new BigDecimal("8"))));
        when(stockRepository.sumQuantity(1L)).thenReturn(Optional.of(new BigDecimal("8")));
        when(movementRepository.save(any(StockMovement.class))).thenAnswer(call -> call.getArgument(0));

        stockService.recordExit(exitOf("2"), "tester");

        verifyNoInteractions(eventPublisher);
    }

    @Test
    void entryWithKnownExternalReferenceIsReplayedWithoutChangingStock() {
        Product product = productWithThreshold("10");
        Warehouse warehouse = activeWarehouse();
        StockMovement existing = new StockMovement();
        existing.setProduct(product);
        existing.setWarehouse(warehouse);
        existing.setType(MovementType.ENTRY);
        existing.setQuantity(new BigDecimal("20"));
        existing.setBalanceAfter(new BigDecimal("20"));
        existing.setPerformedBy("tester");
        when(movementRepository.findByExternalReferenceAndProductIdAndType("REC-1", 1L, MovementType.ENTRY))
                .thenReturn(Optional.of(existing));

        var request = new StockDtos.EntryRequest(1L, 1L, new BigDecimal("20"), null, "REC-1", null);
        StockDtos.MovementResponse response = stockService.recordEntry(request, "tester");

        assertThat(response.externalReference()).isNull();
        assertThat(response.quantity()).isEqualByComparingTo("20");
        verifyNoInteractions(stockRepository);
    }

    @Test
    void exitWithKnownExternalReferenceIsReplayedWithoutChangingStock() {
        Product product = productWithThreshold("10");
        Warehouse warehouse = activeWarehouse();
        StockMovement existing = new StockMovement();
        existing.setProduct(product);
        existing.setWarehouse(warehouse);
        existing.setType(MovementType.EXIT);
        existing.setQuantity(new BigDecimal("5"));
        existing.setBalanceAfter(new BigDecimal("7"));
        existing.setPerformedBy("tester");
        when(movementRepository.findByExternalReferenceAndProductIdAndType("ORDER-CMD-1", 1L, MovementType.EXIT))
                .thenReturn(Optional.of(existing));

        var request = new StockDtos.ExitRequest(1L, 1L, new BigDecimal("5"), null, "ORDER-CMD-1", null);
        StockDtos.MovementResponse response = stockService.recordExit(request, "tester");

        assertThat(response.type()).isEqualTo(MovementType.EXIT);
        verifyNoInteractions(stockRepository);
        verifyNoInteractions(eventPublisher);
    }

    private void givenProductAndWarehouse(Product product, Warehouse warehouse) {
        when(productRepository.findById(1L)).thenReturn(Optional.of(product));
        when(warehouseRepository.findById(1L)).thenReturn(Optional.of(warehouse));
    }

    @Test
    void entryIntoALocationRecordsTheLocationMovement() {
        Product product = productWithThreshold("10");
        Warehouse warehouse = activeWarehouse();
        givenProductAndWarehouse(product, warehouse);
        StorageLocation location = new StorageLocation();
        location.setId(9L);
        location.setCode("A-01");
        when(locationAllocator.requireUsable(9L, warehouse)).thenReturn(location);
        when(stockRepository.findForUpdate(1L, 1L)).thenReturn(Optional.of(new Stock(product, warehouse, BigDecimal.ZERO)));
        when(movementRepository.save(any(StockMovement.class))).thenAnswer(call -> call.getArgument(0));

        stockService.recordEntry(new StockDtos.EntryRequest(1L, 1L, new BigDecimal("4"), null, null, 9L), "tester");

        verify(locationAllocator).applyEntry(eq(product), eq(location), eq(new BigDecimal("4")), any(StockMovement.class), eq("tester"));
    }

    @Test
    void entryWithoutLocationLeavesTheStockUnassigned() {
        Product product = productWithThreshold("10");
        Warehouse warehouse = activeWarehouse();
        givenProductAndWarehouse(product, warehouse);
        when(stockRepository.findForUpdate(1L, 1L)).thenReturn(Optional.of(new Stock(product, warehouse, BigDecimal.ZERO)));
        when(movementRepository.save(any(StockMovement.class))).thenAnswer(call -> call.getArgument(0));

        stockService.recordEntry(new StockDtos.EntryRequest(1L, 1L, new BigDecimal("4"), null, null, null), "tester");

        verifyNoInteractions(locationAllocator);
    }

    @Test
    void exitAppliesThePicksPlannedForTheRequestedLocation() {
        Product product = productWithThreshold("10");
        Warehouse warehouse = activeWarehouse();
        givenProductAndWarehouse(product, warehouse);
        StorageLocation location = new StorageLocation();
        location.setId(9L);
        location.setCode("A-01");
        List<LocationPick> picks = List.of(new LocationPick(location, new BigDecimal("5")));
        when(stockRepository.findForUpdate(1L, 1L)).thenReturn(Optional.of(new Stock(product, warehouse, new BigDecimal("12"))));
        when(stockRepository.sumQuantity(1L)).thenReturn(Optional.of(new BigDecimal("12")));
        when(locationAllocator.planExit(eq(product), eq(warehouse), any(BigDecimal.class), any(BigDecimal.class), eq(9L))).thenReturn(picks);
        when(movementRepository.save(any(StockMovement.class))).thenAnswer(call -> call.getArgument(0));

        stockService.recordExit(new StockDtos.ExitRequest(1L, 1L, new BigDecimal("5"), null, null, 9L), "tester");

        verify(locationAllocator).applyExit(eq(product), eq(picks), any(StockMovement.class), eq("tester"));
    }

    private StockDtos.ExitRequest exitOf(String quantity) {
        return new StockDtos.ExitRequest(1L, 1L, new BigDecimal(quantity), null, null, null);
    }

    private Product productWithThreshold(String threshold) {
        Product product = new Product();
        product.setId(1L);
        product.setReference("P-001");
        product.setName("Palette");
        product.setUnit("pcs");
        product.setMinimumThreshold(new BigDecimal(threshold));
        return product;
    }

    private Warehouse activeWarehouse() {
        Warehouse warehouse = new Warehouse();
        warehouse.setId(1L);
        warehouse.setCode("WH-01");
        warehouse.setName("Entrepôt principal");
        return warehouse;
    }
}
