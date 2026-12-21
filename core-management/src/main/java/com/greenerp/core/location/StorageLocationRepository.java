package com.greenerp.core.location;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface StorageLocationRepository extends JpaRepository<StorageLocation, Long> {

    List<StorageLocation> findByWarehouseIdOrderByCodeAsc(Long warehouseId);

    boolean existsByWarehouseIdAndCodeIgnoreCase(Long warehouseId, String code);

    boolean existsByWarehouseIdAndCodeIgnoreCaseAndIdNot(Long warehouseId, String code, Long id);
}
