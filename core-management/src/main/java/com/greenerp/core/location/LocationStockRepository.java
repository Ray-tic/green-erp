package com.greenerp.core.location;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface LocationStockRepository extends JpaRepository<LocationStock, Long>, JpaSpecificationExecutor<LocationStock> {

    Optional<LocationStock> findByProductIdAndLocationId(Long productId, Long locationId);

    @Query("select sum(ls.quantity) from LocationStock ls "
            + "where ls.product.id = :productId and ls.location.warehouse.id = :warehouseId")
    Optional<BigDecimal> assignedQuantity(@Param("productId") Long productId, @Param("warehouseId") Long warehouseId);

    @Query("select ls from LocationStock ls join fetch ls.location l "
            + "where ls.product.id = :productId and l.warehouse.id = :warehouseId and ls.quantity > 0 order by l.code")
    List<LocationStock> findPositive(@Param("productId") Long productId, @Param("warehouseId") Long warehouseId);

    boolean existsByLocationIdAndQuantityGreaterThan(Long locationId, BigDecimal quantity);
}
