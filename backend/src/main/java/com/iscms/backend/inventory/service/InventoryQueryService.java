package com.iscms.backend.inventory.service;

import com.iscms.backend.common.api.PageResponse;
import com.iscms.backend.inventory.dto.InventoryValuationResponse;
import com.iscms.backend.inventory.dto.StockAvailabilityResponse;
import com.iscms.backend.inventory.dto.StockBalanceResponse;
import com.iscms.backend.inventory.dto.StockMovementResponse;
import com.iscms.backend.inventory.dto.StockSummaryResponse;
import com.iscms.backend.inventory.entity.MovementType;
import com.iscms.backend.security.auth.service.UserPrincipal;
import org.springframework.data.domain.Pageable;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public interface InventoryQueryService {

    PageResponse<StockBalanceResponse> listBalances(
            String keyword,
            Long warehouseId,
            Long productId,
            Long locationId,
            boolean lowStockOnly,
            boolean outOfStockOnly,
            UserPrincipal actor,
            Pageable pageable
    );

    List<StockSummaryResponse> listProductSummaries(String keyword, Long warehouseId, boolean lowStockOnly, boolean outOfStockOnly, UserPrincipal actor);

    List<StockBalanceResponse> getByProduct(Long productId, UserPrincipal actor);

    List<StockBalanceResponse> getByWarehouse(Long warehouseId, UserPrincipal actor);

    List<StockBalanceResponse> listExpiringSoon(int days, UserPrincipal actor);

    InventoryValuationResponse getValuation(Long warehouseId, UserPrincipal actor);

    StockAvailabilityResponse getAvailability(Long productId, Long warehouseId, UserPrincipal actor);

    BigDecimal getOnHandForWarehouseProduct(Long productId, Long warehouseId);

    PageResponse<StockMovementResponse> listMovements(
            Long productId,
            Long warehouseId,
            MovementType movementType,
            String referenceType,
            Instant fromDate,
            Instant toDate,
            UserPrincipal actor,
            Pageable pageable
    );
}
