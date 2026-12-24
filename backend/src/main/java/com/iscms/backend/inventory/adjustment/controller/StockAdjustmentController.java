package com.iscms.backend.inventory.adjustment.controller;

import com.iscms.backend.common.api.ApiResponse;
import com.iscms.backend.common.api.PageResponse;
import com.iscms.backend.inventory.adjustment.dto.CreateAdjustmentRequest;
import com.iscms.backend.inventory.adjustment.dto.StockAdjustmentResponse;
import com.iscms.backend.inventory.adjustment.entity.StockAdjustmentStatus;
import com.iscms.backend.inventory.adjustment.service.StockAdjustmentService;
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

import java.util.Map;

@RestController
@RequestMapping("/api/v1/adjustments")
@RequiredArgsConstructor
@Tag(name = "Stock Adjustment Management", description = "Stock adjustment requests with maker-checker approval and inventory movement posting")
public class StockAdjustmentController {

    private final StockAdjustmentService adjustmentService;

    @GetMapping
    @PreAuthorize("hasAuthority('ADJUSTMENT_READ')")
    @Operation(summary = "List stock adjustments with filtering and pagination")
    public ResponseEntity<ApiResponse<PageResponse<StockAdjustmentResponse>>> list(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Long warehouseId,
            @RequestParam(required = false) StockAdjustmentStatus status,
            @AuthenticationPrincipal UserPrincipal actor,
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable
    ) {
        return ResponseEntity.ok(ApiResponse.ok(adjustmentService.list(keyword, warehouseId, status, actor, pageable)));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('ADJUSTMENT_READ')")
    @Operation(summary = "Get stock adjustment details")
    public ResponseEntity<ApiResponse<StockAdjustmentResponse>> get(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ResponseEntity.ok(ApiResponse.ok(adjustmentService.get(id, actor)));
    }

    @PostMapping
    @PreAuthorize("hasAuthority('ADJUSTMENT_CREATE')")
    @Operation(summary = "Create draft stock adjustment request")
    public ResponseEntity<ApiResponse<StockAdjustmentResponse>> create(
            @Valid @RequestBody CreateAdjustmentRequest request,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Stock adjustment created", adjustmentService.create(request, actor)));
    }

    @PostMapping("/{id}/submit")
    @PreAuthorize("hasAuthority('ADJUSTMENT_CREATE')")
    @Operation(summary = "Submit stock adjustment for manager approval")
    public ResponseEntity<ApiResponse<StockAdjustmentResponse>> submit(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ResponseEntity.ok(ApiResponse.ok("Stock adjustment submitted", adjustmentService.submit(id, actor)));
    }

    @PostMapping("/{id}/approve")
    @PreAuthorize("hasAuthority('ADJUSTMENT_APPROVE')")
    @Operation(summary = "Approve pending stock adjustment (maker-checker enforced)")
    public ResponseEntity<ApiResponse<StockAdjustmentResponse>> approve(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ResponseEntity.ok(ApiResponse.ok("Stock adjustment approved", adjustmentService.approve(id, actor)));
    }

    @PostMapping("/{id}/reject")
    @PreAuthorize("hasAuthority('ADJUSTMENT_APPROVE')")
    @Operation(summary = "Reject pending stock adjustment (maker-checker enforced)")
    public ResponseEntity<ApiResponse<StockAdjustmentResponse>> reject(
            @PathVariable Long id,
            @RequestBody(required = false) Map<String, String> body,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        String reason = body != null ? body.get("reason") : null;
        return ResponseEntity.ok(ApiResponse.ok("Stock adjustment rejected", adjustmentService.reject(id, reason, actor)));
    }

    @PostMapping("/{id}/confirm")
    @PreAuthorize("hasAuthority('ADJUSTMENT_CONFIRM')")
    @Operation(summary = "Confirm approved stock adjustment and post inventory movements")
    public ResponseEntity<ApiResponse<StockAdjustmentResponse>> confirm(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ResponseEntity.ok(ApiResponse.ok("Stock adjustment confirmed", adjustmentService.confirm(id, actor)));
    }

    @PostMapping("/{id}/cancel")
    @PreAuthorize("hasAuthority('ADJUSTMENT_CREATE')")
    @Operation(summary = "Cancel non-confirmed stock adjustment")
    public ResponseEntity<ApiResponse<StockAdjustmentResponse>> cancel(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ResponseEntity.ok(ApiResponse.ok("Stock adjustment cancelled", adjustmentService.cancel(id, actor)));
    }
}
