package com.iscms.backend.warehouse.repository;

import com.iscms.backend.warehouse.entity.WarehouseLocation;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface WarehouseLocationRepository extends JpaRepository<WarehouseLocation, Long> {
    List<WarehouseLocation> findByWarehouseIdOrderByCodeAsc(Long warehouseId);
    Optional<WarehouseLocation> findByIdAndWarehouseId(Long id, Long warehouseId);
    boolean existsByWarehouseIdAndCodeIgnoreCase(Long warehouseId, String code);
    boolean existsByWarehouseId(Long warehouseId);
}
