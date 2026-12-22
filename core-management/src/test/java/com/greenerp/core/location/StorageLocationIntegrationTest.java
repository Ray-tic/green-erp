package com.greenerp.core.location;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.greenerp.core.AbstractIntegrationTest;
import com.greenerp.core.category.Category;
import com.greenerp.core.category.CategoryRepository;
import com.greenerp.core.common.BusinessRuleException;
import com.greenerp.core.product.Product;
import com.greenerp.core.product.ProductRepository;
import com.greenerp.core.stock.StockDtos;
import com.greenerp.core.stock.StockService;
import com.greenerp.core.warehouse.Warehouse;
import com.greenerp.core.warehouse.WarehouseRepository;
import java.math.BigDecimal;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.transaction.annotation.Transactional;

@Transactional
class StorageLocationIntegrationTest extends AbstractIntegrationTest {

    private static final String USER = "tester";

    @Autowired
    private CategoryRepository categoryRepository;
    @Autowired
    private ProductRepository productRepository;
    @Autowired
    private WarehouseRepository warehouseRepository;
    @Autowired
    private StorageLocationRepository storageLocationRepository;
    @Autowired
    private LocationStockRepository locationStockRepository;
    @Autowired
    private LocationService locationService;
    @Autowired
    private PlacementService placementService;
    @Autowired
    private StockService stockService;

    private Product product;
    private Warehouse main;
    private Warehouse second;
    private LocationDtos.Response locationA;
    private LocationDtos.Response locationB;

    @BeforeEach
    void setUp() {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        Category category = new Category();
        category.setName("Catégorie " + suffix);
        categoryRepository.save(category);
        product = new Product();
        product.setReference("P-" + suffix);
        product.setName("Bac " + suffix);
        product.setCategory(category);
        product.setUnit("pcs");
        product.setMinimumThreshold(BigDecimal.ZERO);
        productRepository.save(product);
        main = warehouse("WH1-" + suffix);
        second = warehouse("WH2-" + suffix);
        locationA = locationService.create(main.getId(), new LocationDtos.Request("A-01", "Allée A", null));
        locationB = locationService.create(main.getId(), new LocationDtos.Request("B-02", "Allée B", null));
        stockService.recordEntry(
                new StockDtos.EntryRequest(product.getId(), main.getId(), new BigDecimal("20"), "Stock initial", null, null), USER);
    }

    @Test
    void putAwayMovesStockBetweenUnassignedAndLocationsWithoutChangingTheTotal() {
        move(null, locationA.id(), "8");
        move(null, locationB.id(), "5");
        assertPlacement(main, 20, 7, 8, 5);

        move(locationA.id(), locationB.id(), "3");
        assertPlacement(main, 20, 7, 5, 8);

        move(locationB.id(), null, "2");
        assertPlacement(main, 20, 9, 5, 6);
    }

    @Test
    void movesBeyondWhatTheSourceHoldsAreRejectedAndChangeNothing() {
        move(null, locationA.id(), "8");

        assertThatThrownBy(() -> move(null, locationB.id(), "50")).isInstanceOf(BusinessRuleException.class);
        assertThatThrownBy(() -> move(locationA.id(), locationB.id(), "9")).isInstanceOf(BusinessRuleException.class);
        assertThatThrownBy(() -> move(locationA.id(), locationA.id(), "1")).isInstanceOf(BusinessRuleException.class);

        assertPlacement(main, 20, 12, 8, 0);
    }

    @Test
    void entryCanTargetALocationDirectly() {
        stockService.recordEntry(new StockDtos.EntryRequest(
                product.getId(), main.getId(), new BigDecimal("4"), "Réception directe", null, locationA.id()), USER);

        assertPlacement(main, 24, 20, 4, 0);
    }

    @Test
    void exitFromALocationOnlyTouchesThatLocation() {
        move(null, locationA.id(), "8");

        stockService.recordExit(new StockDtos.ExitRequest(
                product.getId(), main.getId(), new BigDecimal("2"), "Prélèvement", null, locationA.id()), USER);

        assertPlacement(main, 18, 12, 6, 0);
        assertThatThrownBy(() -> stockService.recordExit(new StockDtos.ExitRequest(
                        product.getId(), main.getId(), new BigDecimal("50"), null, null, locationA.id()), USER))
                .isInstanceOf(BusinessRuleException.class);
    }

    @Test
    void exitWithoutLocationTakesUnassignedStockFirstThenLocationsByAscendingCode() {
        move(null, locationA.id(), "8");
        move(null, locationB.id(), "5");

        stockService.recordExit(new StockDtos.ExitRequest(
                product.getId(), main.getId(), new BigDecimal("10"), "Sortie automatique", null, null), USER);

        assertPlacement(main, 10, 0, 5, 5);
    }

    @Test
    void transferTakesFromLocationsAndLandsUnassignedInTheDestination() {
        move(null, locationB.id(), "5");

        stockService.recordTransfer(new StockDtos.TransferRequest(
                product.getId(), main.getId(), second.getId(), new BigDecimal("17"), "Transfert"), USER);

        assertPlacement(main, 3, 0, 0, 3);
        LocationDtos.PlacementResponse destination = placementService.placements(product.getId(), second.getId()).get(0);
        assertThat(destination.total()).isEqualByComparingTo("17");
        assertThat(destination.unassigned()).isEqualByComparingTo("17");
        assertThat(destination.locations()).isEmpty();
    }

    @Test
    void locationMovementsAreLoggedAndLinkedToTheStockMovement() {
        move(null, locationA.id(), "8");
        stockService.recordExit(new StockDtos.ExitRequest(
                product.getId(), main.getId(), new BigDecimal("2"), "Prélèvement", null, locationA.id()), USER);

        var movements = placementService.movements(product.getId(), main.getId(), 0, 50).content();

        assertThat(movements).extracting(LocationDtos.LocationMovementResponse::kind)
                .contains(LocationMovementKind.MOVE_IN, LocationMovementKind.EXIT);
        assertThat(movements).filteredOn(movement -> movement.kind() == LocationMovementKind.EXIT)
                .allSatisfy(movement -> assertThat(movement.stockMovementId()).isNotNull());
        assertThat(movements).filteredOn(movement -> movement.kind() == LocationMovementKind.MOVE_IN)
                .allSatisfy(movement -> assertThat(movement.stockMovementId()).isNull());
    }

    @Test
    void locationHoldingStockCannotBeDeactivated() {
        move(null, locationA.id(), "1");

        assertThatThrownBy(() -> locationService.deactivate(locationA.id())).isInstanceOf(BusinessRuleException.class);
        assertThat(locationService.deactivate(locationB.id()).active()).isFalse();
    }

    @Test
    void databaseRejectsNegativeLocationStock() {
        StorageLocation location = storageLocationRepository.findById(locationA.id()).orElseThrow();

        assertThatThrownBy(() -> locationStockRepository.saveAndFlush(new LocationStock(product, location, new BigDecimal("-1"))))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void databaseRejectsTheSameLocationCodeTwiceInOneWarehouse() {
        StorageLocation duplicate = new StorageLocation();
        duplicate.setWarehouse(warehouseRepository.findById(main.getId()).orElseThrow());
        duplicate.setCode("A-01");
        duplicate.setName("Doublon");

        assertThatThrownBy(() -> storageLocationRepository.saveAndFlush(duplicate))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    private Warehouse warehouse(String code) {
        Warehouse warehouse = new Warehouse();
        warehouse.setCode(code);
        warehouse.setName("Entrepôt " + code);
        return warehouseRepository.save(warehouse);
    }

    private void move(Long from, Long to, String quantity) {
        placementService.move(
                new LocationDtos.MoveRequest(product.getId(), main.getId(), from, to, new BigDecimal(quantity), "Test"), USER);
    }

    private void assertPlacement(Warehouse warehouse, int total, int unassigned, int inA, int inB) {
        LocationDtos.PlacementResponse placement = placementService.placements(product.getId(), warehouse.getId()).get(0);
        assertThat(placement.total()).isEqualByComparingTo(String.valueOf(total));
        assertThat(placement.unassigned()).isEqualByComparingTo(String.valueOf(unassigned));
        assertThat(quantityIn(placement, "A-01")).isEqualByComparingTo(String.valueOf(inA));
        assertThat(quantityIn(placement, "B-02")).isEqualByComparingTo(String.valueOf(inB));
    }

    private static BigDecimal quantityIn(LocationDtos.PlacementResponse placement, String code) {
        return placement.locations().stream()
                .filter(location -> location.locationCode().equals(code))
                .map(LocationDtos.LocationQuantity::quantity)
                .findFirst()
                .orElse(BigDecimal.ZERO);
    }
}
