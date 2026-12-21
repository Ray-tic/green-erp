package com.greenerp.core.stock;

import com.greenerp.core.common.BusinessRuleException;
import com.greenerp.core.common.NotFoundException;
import com.greenerp.core.common.PageResponse;
import com.greenerp.core.event.LowStockDetected;
import com.greenerp.core.location.LocationPick;
import com.greenerp.core.location.LocationStockAllocator;
import com.greenerp.core.location.StorageLocation;
import com.greenerp.core.product.Product;
import com.greenerp.core.product.ProductRepository;
import com.greenerp.core.warehouse.Warehouse;
import com.greenerp.core.warehouse.WarehouseRepository;
import jakarta.persistence.criteria.Predicate;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class StockService {

    private static final int MAX_PAGE_SIZE = 100;

    private final ProductRepository productRepository;
    private final WarehouseRepository warehouseRepository;
    private final StockRepository stockRepository;
    private final StockMovementRepository movementRepository;
    private final ApplicationEventPublisher eventPublisher;
    private final LocationStockAllocator locationAllocator;

    @Transactional(readOnly = true)
    public List<StockDtos.StockLevelResponse> listLevels(Long productId, Long warehouseId) {
        Sort sort = Sort.by("product.reference", "warehouse.code");
        return stockRepository.findAll(matching(productId, warehouseId), sort).stream()
                .map(StockDtos.StockLevelResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public PageResponse<StockDtos.MovementResponse> listMovements(
            Long productId, Long warehouseId, int page, int size) {
        PageRequest pageable = PageRequest.of(
                Math.max(page, 0),
                Math.min(Math.max(size, 1), MAX_PAGE_SIZE),
                Sort.by(Sort.Direction.DESC, "createdAt", "id"));
        return PageResponse.from(
                movementRepository.findAll(matching(productId, warehouseId), pageable),
                StockDtos.MovementResponse::from);
    }

    @Transactional
    public StockDtos.MovementResponse recordEntry(StockDtos.EntryRequest request, String user) {
        if (request.externalReference() != null) {
            var replay = movementRepository.findByExternalReferenceAndProductIdAndType(
                    request.externalReference(), request.productId(), MovementType.ENTRY);
            if (replay.isPresent()) {
                return StockDtos.MovementResponse.from(replay.get());
            }
        }
        Product product = activeProduct(request.productId());
        Warehouse warehouse = activeWarehouse(request.warehouseId());
        StorageLocation location =
                request.locationId() == null ? null : locationAllocator.requireUsable(request.locationId(), warehouse);

        Stock stock = lockOrCreate(product, warehouse);
        stock.setQuantity(stock.getQuantity().add(request.quantity()));

        StockMovement movement = newMovement(product, warehouse, MovementType.ENTRY, request.quantity(), stock, user);
        movement.setReason(request.reason());
        movement.setExternalReference(request.externalReference());
        StockMovement saved = movementRepository.save(movement);
        if (location != null) {
            locationAllocator.applyEntry(product, location, request.quantity(), saved, user);
        }
        return StockDtos.MovementResponse.from(saved);
    }

    @Transactional
    public StockDtos.MovementResponse recordExit(StockDtos.ExitRequest request, String user) {
        if (request.externalReference() != null) {
            var replay = movementRepository.findByExternalReferenceAndProductIdAndType(
                    request.externalReference(), request.productId(), MovementType.EXIT);
            if (replay.isPresent()) {
                return StockDtos.MovementResponse.from(replay.get());
            }
        }
        Product product = activeProduct(request.productId());
        Warehouse warehouse = activeWarehouse(request.warehouseId());

        Stock stock = stockRepository.findForUpdate(product.getId(), warehouse.getId())
                .orElseGet(() -> new Stock(product, warehouse, BigDecimal.ZERO));
        requireSufficient(stock, request.quantity(), product, warehouse);
        List<LocationPick> picks =
                locationAllocator.planExit(product, warehouse, stock.getQuantity(), request.quantity(), request.locationId());

        BigDecimal totalBefore = totalQuantity(product.getId());
        stock.setQuantity(stock.getQuantity().subtract(request.quantity()));

        StockMovement movement = newMovement(product, warehouse, MovementType.EXIT, request.quantity(), stock, user);
        movement.setReason(request.reason());
        movement.setExternalReference(request.externalReference());
        StockMovement saved = movementRepository.save(movement);
        locationAllocator.applyExit(product, picks, saved, user);

        publishIfThresholdCrossed(product, totalBefore, totalBefore.subtract(request.quantity()));
        return StockDtos.MovementResponse.from(saved);
    }

    @Transactional
    public List<StockDtos.MovementResponse> recordTransfer(StockDtos.TransferRequest request, String user) {
        if (request.sourceWarehouseId().equals(request.destinationWarehouseId())) {
            throw new BusinessRuleException("Les entrepôts source et destination doivent être différents");
        }
        Product product = activeProduct(request.productId());
        Warehouse source = activeWarehouse(request.sourceWarehouseId());
        Warehouse destination = activeWarehouse(request.destinationWarehouseId());

        Map<Long, Stock> lockedStocks = lockInIdOrder(product, source, destination);
        Stock sourceStock = lockedStocks.get(source.getId());
        Stock destinationStock = lockedStocks.get(destination.getId());
        requireSufficient(sourceStock, request.quantity(), product, source);
        List<LocationPick> picks =
                locationAllocator.planExit(product, source, sourceStock.getQuantity(), request.quantity(), null);

        sourceStock.setQuantity(sourceStock.getQuantity().subtract(request.quantity()));
        destinationStock.setQuantity(destinationStock.getQuantity().add(request.quantity()));

        UUID transferId = UUID.randomUUID();
        StockMovement out = newMovement(product, source, MovementType.TRANSFER_OUT, request.quantity(), sourceStock, user);
        StockMovement in = newMovement(product, destination, MovementType.TRANSFER_IN, request.quantity(), destinationStock, user);
        for (StockMovement movement : List.of(out, in)) {
            movement.setReason(request.reason());
            movement.setTransferId(transferId);
        }
        List<StockMovement> saved = movementRepository.saveAll(List.of(out, in));
        locationAllocator.applyExit(product, picks, saved.get(0), user);
        return saved.stream().map(StockDtos.MovementResponse::from).toList();
    }

    private Product activeProduct(Long id) {
        Product product = productRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Produit introuvable : " + id));
        if (!product.isActive()) {
            throw new BusinessRuleException("Le produit « " + product.getReference() + " » est désactivé");
        }
        return product;
    }

    private Warehouse activeWarehouse(Long id) {
        Warehouse warehouse = warehouseRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Entrepôt introuvable : " + id));
        if (!warehouse.isActive()) {
            throw new BusinessRuleException("L'entrepôt « " + warehouse.getCode() + " » est désactivé");
        }
        return warehouse;
    }

    private Stock lockOrCreate(Product product, Warehouse warehouse) {
        return stockRepository.findForUpdate(product.getId(), warehouse.getId())
                .orElseGet(() -> stockRepository.save(new Stock(product, warehouse, BigDecimal.ZERO)));
    }

    // Verrouiller toujours dans le même ordre évite l'interblocage entre deux transferts croisés A→B et B→A.
    private Map<Long, Stock> lockInIdOrder(Product product, Warehouse... warehouses) {
        Map<Long, Stock> locked = new LinkedHashMap<>();
        Arrays.stream(warehouses)
                .sorted(Comparator.comparing(Warehouse::getId))
                .forEach(warehouse -> locked.put(warehouse.getId(), lockOrCreate(product, warehouse)));
        return locked;
    }

    private void requireSufficient(Stock stock, BigDecimal requested, Product product, Warehouse warehouse) {
        if (stock.getQuantity().compareTo(requested) < 0) {
            throw new BusinessRuleException(String.format(
                    "Stock insuffisant pour %s dans l'entrepôt %s : disponible %s %s, demandé %s %s",
                    product.getReference(), warehouse.getCode(),
                    stock.getQuantity().stripTrailingZeros().toPlainString(), product.getUnit(),
                    requested.stripTrailingZeros().toPlainString(), product.getUnit()));
        }
    }

    private BigDecimal totalQuantity(Long productId) {
        return stockRepository.sumQuantity(productId).orElse(BigDecimal.ZERO);
    }

    private StockMovement newMovement(
            Product product, Warehouse warehouse, MovementType type, BigDecimal quantity, Stock stockAfter, String user) {
        StockMovement movement = new StockMovement();
        movement.setProduct(product);
        movement.setWarehouse(warehouse);
        movement.setType(type);
        movement.setQuantity(quantity);
        movement.setBalanceAfter(stockAfter.getQuantity());
        movement.setPerformedBy(user);
        return movement;
    }

    // L'événement n'est émis qu'au franchissement du seuil, pas à chaque sortie sous le seuil, pour éviter
    // de créer une demande d'achat par mouvement.
    private void publishIfThresholdCrossed(Product product, BigDecimal totalBefore, BigDecimal totalAfter) {
        BigDecimal threshold = product.getMinimumThreshold();
        boolean crossed = threshold.signum() > 0
                && totalBefore.compareTo(threshold) >= 0
                && totalAfter.compareTo(threshold) < 0;
        if (crossed) {
            eventPublisher.publishEvent(new LowStockDetected(
                    UUID.randomUUID(),
                    LowStockDetected.CURRENT_VERSION,
                    Instant.now(),
                    product.getId(),
                    product.getReference(),
                    product.getName(),
                    totalAfter,
                    threshold,
                    product.getUnit()));
        }
    }

    private static <T> Specification<T> matching(Long productId, Long warehouseId) {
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
}
