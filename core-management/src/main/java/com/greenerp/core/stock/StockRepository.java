package com.greenerp.core.stock;

import jakarta.persistence.LockModeType;
import java.math.BigDecimal;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface StockRepository extends JpaRepository<Stock, Long>, JpaSpecificationExecutor<Stock> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from Stock s where s.product.id = :productId and s.warehouse.id = :warehouseId")
    Optional<Stock> findForUpdate(@Param("productId") Long productId, @Param("warehouseId") Long warehouseId);

    @Query("select sum(s.quantity) from Stock s where s.product.id = :productId")
    Optional<BigDecimal> sumQuantity(@Param("productId") Long productId);

    boolean existsByProductIdAndQuantityGreaterThan(Long productId, BigDecimal quantity);

    boolean existsByWarehouseIdAndQuantityGreaterThan(Long warehouseId, BigDecimal quantity);
}
