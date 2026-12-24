package com.iscms.backend.inventory.repository;

import com.iscms.backend.inventory.entity.MovementType;
import com.iscms.backend.inventory.entity.StockMovement;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface StockMovementRepository extends JpaRepository<StockMovement, Long>, JpaSpecificationExecutor<StockMovement> {

    boolean existsByReferenceTypeAndReferenceIdAndReferenceLineIdAndMovementType(
            String referenceType,
            Long referenceId,
            Long referenceLineId,
            MovementType movementType
    );

    boolean existsByProductId(Long productId);

    boolean existsByWarehouseId(Long warehouseId);

    boolean existsByLocationId(Long locationId);
}
