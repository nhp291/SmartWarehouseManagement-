package com.iscms.backend.inventory.stocktake.controller;

import com.iscms.backend.common.api.ApiResponse;
import com.iscms.backend.common.api.PageResponse;
import com.iscms.backend.inventory.adjustment.dto.StockAdjustmentResponse;
import com.iscms.backend.inventory.stocktake.dto.CreateStocktakeRequest;
import com.iscms.backend.inventory.stocktake.dto.RecordStocktakeCountsRequest;
import com.iscms.backend.inventory.stocktake.dto.StocktakeResponse;
import com.iscms.backend.inventory.stocktake.entity.StocktakeStatus;
import com.iscms.backend.inventory.stocktake.service.StocktakeService;
import com.iscms.backend.security.auth.service.UserPrincipal;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/stocktakes")
@RequiredArgsConstructor
@Tag(name = "Stocktake Management", description = "Physical warehouse stock counting and variance-to-adjustment workflow")
public class StocktakeController {

    private final StocktakeService stocktakeService;

    @GetMapping
    @PreAuthorize("hasAuthority('STOCKTAKE_READ')")
    @Operation(summary = "List stocktakes with filtering and pagination")
    public ResponseEntity<ApiResponse<PageResponse<StocktakeResponse>>> list(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Long warehouseId,
            @RequestParam(required = false) StocktakeStatus status,
            @AuthenticationPrincipal UserPrincipal actor,
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable
    ) {
        return ResponseEntity.ok(ApiResponse.ok(stocktakeService.list(keyword, warehouseId, status, actor, pageable)));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('STOCKTAKE_READ')")
    @Operation(summary = "Get stocktake details")
    public ResponseEntity<ApiResponse<StocktakeResponse>> get(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ResponseEntity.ok(ApiResponse.ok(stocktakeService.get(id, actor)));
    }

    @PostMapping
    @PreAuthorize("hasAuthority('STOCKTAKE_MANAGE')")
    @Operation(summary = "Create draft stocktake capturing system quantities")
    public ResponseEntity<ApiResponse<StocktakeResponse>> create(
            @Valid @RequestBody CreateStocktakeRequest request,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Stocktake created", stocktakeService.create(request, actor)));
    }

    @PostMapping("/{id}/start")
    @PreAuthorize("hasAuthority('STOCKTAKE_MANAGE')")
    @Operation(summary = "Start stocktake session")
    public ResponseEntity<ApiResponse<StocktakeResponse>> start(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ResponseEntity.ok(ApiResponse.ok("Stocktake started", stocktakeService.start(id, actor)));
    }

    @PostMapping("/{id}/counts")
    @PreAuthorize("hasAuthority('STOCKTAKE_MANAGE')")
    @Operation(summary = "Record physical counts without altering inventory balances")
    public ResponseEntity<ApiResponse<StocktakeResponse>> recordCounts(
            @PathVariable Long id,
            @Valid @RequestBody RecordStocktakeCountsRequest request,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ResponseEntity.ok(ApiResponse.ok("Counts recorded", stocktakeService.recordCounts(id, request, actor)));
    }

    @PostMapping("/{id}/complete")
    @PreAuthorize("hasAuthority('STOCKTAKE_COMPLETE')")
    @Operation(summary = "Complete stocktake session")
    public ResponseEntity<ApiResponse<StocktakeResponse>> complete(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ResponseEntity.ok(ApiResponse.ok("Stocktake completed", stocktakeService.complete(id, actor)));
    }

    @PostMapping("/{id}/request-adjustment")
    @PreAuthorize("hasAuthority('ADJUSTMENT_CREATE')")
    @Operation(summary = "Generate a draft stock adjustment from completed stocktake variances")
    public ResponseEntity<ApiResponse<StockAdjustmentResponse>> requestAdjustment(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Adjustment request created from stocktake", stocktakeService.requestAdjustment(id, actor)));
    }

    @PostMapping("/{id}/cancel")
    @PreAuthorize("hasAuthority('STOCKTAKE_COMPLETE')")
    @Operation(summary = "Cancel non-completed stocktake")
    public ResponseEntity<ApiResponse<StocktakeResponse>> cancel(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ResponseEntity.ok(ApiResponse.ok("Stocktake cancelled", stocktakeService.cancel(id, actor)));
    }
}
