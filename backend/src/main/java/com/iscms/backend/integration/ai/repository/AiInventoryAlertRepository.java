package com.iscms.backend.integration.ai.repository;

import com.iscms.backend.integration.ai.entity.AiInventoryAlert;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.Optional;

public interface AiInventoryAlertRepository
        extends JpaRepository<AiInventoryAlert, Long>, JpaSpecificationExecutor<AiInventoryAlert> {

    Optional<AiInventoryAlert> findFirstByProductIdAndWarehouseIdAndAlertTypeAndStatusOrderByDetectedAtDesc(
            Long productId,
            Long warehouseId,
            String alertType,
            String status
    );

    long countByStatus(String status);
}
