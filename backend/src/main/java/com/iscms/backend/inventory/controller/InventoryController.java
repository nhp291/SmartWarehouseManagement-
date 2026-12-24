package com.iscms.backend.inventory.controller;

import com.iscms.backend.common.api.ApiResponse;
import com.iscms.backend.common.api.PageResponse;
import com.iscms.backend.inventory.dto.InventoryValuationResponse;
import com.iscms.backend.inventory.dto.StockAvailabilityResponse;
import com.iscms.backend.inventory.dto.StockBalanceResponse;
import com.iscms.backend.inventory.dto.StockMovementResponse;
import com.iscms.backend.inventory.dto.StockSummaryResponse;
import com.iscms.backend.inventory.entity.MovementType;
import com.iscms.backend.inventory.service.InventoryQueryService;
import com.iscms.backend.security.auth.service.UserPrincipal;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.List;

@RestController
@RequestMapping("/api/v1/inventory")
@RequiredArgsConstructor
@Tag(name = "Inventory Management", description = "Read-only stock balances, availability, valuation, expiry tracking, and stock movements")
public class InventoryController {

    private final InventoryQueryService inventoryQueryService;

    @GetMapping
    @PreAuthorize("hasAuthority('INVENTORY_READ')")
    @Operation(summary = "Aggregated inventory summary by product", description = "Supports keyword, warehouseId, lowStockOnly, and outOfStockOnly filters.")
    public ResponseEntity<ApiResponse<List<StockSummaryResponse>>> listSummaries(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Long warehouseId,
            @RequestParam(defaultValue = "false") boolean lowStockOnly,
            @RequestParam(defaultValue = "false") boolean outOfStockOnly,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                inventoryQueryService.listProductSummaries(keyword, warehouseId, lowStockOnly, outOfStockOnly, actor)
        ));
    }

    @GetMapping("/balances")
    @PreAuthorize("hasAuthority('INVENTORY_READ')")
    @Operation(summary = "Paginated stock balances by warehouse, location, and lot")
    public ResponseEntity<ApiResponse<PageResponse<StockBalanceResponse>>> listBalances(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Long warehouseId,
            @RequestParam(required = false) Long productId,
            @RequestParam(required = false) Long locationId,
            @RequestParam(defaultValue = "false") boolean lowStockOnly,
            @RequestParam(defaultValue = "false") boolean outOfStockOnly,
            @AuthenticationPrincipal UserPrincipal actor,
            @PageableDefault(size = 20) Pageable pageable
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                inventoryQueryService.listBalances(
                        keyword, warehouseId, productId, locationId, lowStockOnly, outOfStockOnly, actor, pageable
                )
        ));
    }

    @GetMapping("/products/{productId}")
    @PreAuthorize("hasAuthority('INVENTORY_READ')")
    @Operation(summary = "View stock balances for a specific product across warehouses")
    public ResponseEntity<ApiResponse<List<StockBalanceResponse>>> getByProduct(
            @PathVariable Long productId,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ResponseEntity.ok(ApiResponse.ok(inventoryQueryService.getByProduct(productId, actor)));
    }

    @GetMapping("/warehouses/{warehouseId}")
    @PreAuthorize("hasAuthority('INVENTORY_READ')")
    @Operation(summary = "View stock balances in a specific warehouse")
    public ResponseEntity<ApiResponse<List<StockBalanceResponse>>> getByWarehouse(
            @PathVariable Long warehouseId,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ResponseEntity.ok(ApiResponse.ok(inventoryQueryService.getByWarehouse(warehouseId, actor)));
    }

    @GetMapping("/availability")
    @PreAuthorize("hasAuthority('INVENTORY_READ')")
    @Operation(summary = "Check available, on-hand, reserved, and in-transit stock for a product in a warehouse")
    public ResponseEntity<ApiResponse<StockAvailabilityResponse>> getAvailability(
            @RequestParam Long productId,
            @RequestParam Long warehouseId,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ResponseEntity.ok(ApiResponse.ok(inventoryQueryService.getAvailability(productId, warehouseId, actor)));
    }

    @GetMapping("/expiring")
    @PreAuthorize("hasAuthority('INVENTORY_READ')")
    @Operation(summary = "List stock lots expiring within specified days")
    public ResponseEntity<ApiResponse<List<StockBalanceResponse>>> listExpiringSoon(
            @RequestParam(defaultValue = "30") int days,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ResponseEntity.ok(ApiResponse.ok(inventoryQueryService.listExpiringSoon(days, actor)));
    }

    @GetMapping("/valuation")
    @PreAuthorize("hasAuthority('INVENTORY_VALUATION_READ')")
    @Operation(summary = "Calculate total and per-warehouse inventory valuation")
    public ResponseEntity<ApiResponse<InventoryValuationResponse>> getValuation(
            @RequestParam(required = false) Long warehouseId,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ResponseEntity.ok(ApiResponse.ok(inventoryQueryService.getValuation(warehouseId, actor)));
    }

    @GetMapping("/movements")
    @PreAuthorize("hasAuthority('INVENTORY_READ')")
    @Operation(summary = "View immutable stock movement history with filtering and pagination")
    public ResponseEntity<ApiResponse<PageResponse<StockMovementResponse>>> listMovements(
            @RequestParam(required = false) Long productId,
            @RequestParam(required = false) Long warehouseId,
            @RequestParam(required = false) MovementType movementType,
            @RequestParam(required = false) String referenceType,
            @RequestParam(required = false) Instant fromDate,
            @RequestParam(required = false) Instant toDate,
            @AuthenticationPrincipal UserPrincipal actor,
            @PageableDefault(size = 20, sort = "movementAt", direction = Sort.Direction.DESC) Pageable pageable
    ) {
        return ResponseEntity.ok(ApiResponse.ok(inventoryQueryService.listMovements(
                productId, warehouseId, movementType, referenceType, fromDate, toDate, actor, pageable
        )));
    }
}
