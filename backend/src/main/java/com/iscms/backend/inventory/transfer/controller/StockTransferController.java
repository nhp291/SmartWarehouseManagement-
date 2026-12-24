package com.iscms.backend.inventory.transfer.controller;

import com.iscms.backend.common.api.ApiResponse;
import com.iscms.backend.common.api.PageResponse;
import com.iscms.backend.inventory.transfer.dto.CreateStockTransferRequest;
import com.iscms.backend.inventory.transfer.dto.ReceiveStockTransferRequest;
import com.iscms.backend.inventory.transfer.dto.StockTransferResponse;
import com.iscms.backend.inventory.transfer.entity.StockTransferStatus;
import com.iscms.backend.inventory.transfer.service.StockTransferService;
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
@RequestMapping("/api/v1/transfers")
@RequiredArgsConstructor
@Tag(name = "Stock Transfer Management", description = "Inter-warehouse stock transfer with IN_TRANSIT tracking and partial receiving")
public class StockTransferController {

    private final StockTransferService transferService;

    @GetMapping
    @PreAuthorize("hasAuthority('TRANSFER_READ')")
    @Operation(summary = "List stock transfers with filtering and pagination")
    public ResponseEntity<ApiResponse<PageResponse<StockTransferResponse>>> list(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Long sourceWarehouseId,
            @RequestParam(required = false) Long destWarehouseId,
            @RequestParam(required = false) StockTransferStatus status,
            @AuthenticationPrincipal UserPrincipal actor,
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                transferService.list(keyword, sourceWarehouseId, destWarehouseId, status, actor, pageable)
        ));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('TRANSFER_READ')")
    @Operation(summary = "Get stock transfer details")
    public ResponseEntity<ApiResponse<StockTransferResponse>> get(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ResponseEntity.ok(ApiResponse.ok(transferService.get(id, actor)));
    }

    @PostMapping
    @PreAuthorize("hasAuthority('TRANSFER_CREATE')")
    @Operation(summary = "Create draft stock transfer between two distinct warehouses")
    public ResponseEntity<ApiResponse<StockTransferResponse>> create(
            @Valid @RequestBody CreateStockTransferRequest request,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Stock transfer created", transferService.create(request, actor)));
    }

    @PostMapping("/{id}/submit")
    @PreAuthorize("hasAuthority('TRANSFER_SUBMIT')")
    @Operation(summary = "Submit draft stock transfer after checking source warehouse availability")
    public ResponseEntity<ApiResponse<StockTransferResponse>> submit(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ResponseEntity.ok(ApiResponse.ok("Stock transfer submitted", transferService.submit(id, actor)));
    }

    @PostMapping("/{id}/approve")
    @PreAuthorize("hasAuthority('TRANSFER_APPROVE')")
    @Operation(summary = "Approve pending stock transfer (maker-checker enforced)")
    public ResponseEntity<ApiResponse<StockTransferResponse>> approve(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ResponseEntity.ok(ApiResponse.ok("Stock transfer approved", transferService.approve(id, actor)));
    }

    @PostMapping("/{id}/reject")
    @PreAuthorize("hasAuthority('TRANSFER_APPROVE')")
    @Operation(summary = "Reject pending stock transfer (maker-checker enforced)")
    public ResponseEntity<ApiResponse<StockTransferResponse>> reject(
            @PathVariable Long id,
            @RequestBody(required = false) Map<String, String> body,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        String reason = body != null ? body.get("reason") : null;
        return ResponseEntity.ok(ApiResponse.ok("Stock transfer rejected", transferService.reject(id, reason, actor)));
    }

    @PostMapping("/{id}/dispatch")
    @PreAuthorize("hasAuthority('TRANSFER_DISPATCH')")
    @Operation(summary = "Dispatch approved stock transfer from source warehouse (records TRANSFER_OUT & IN_TRANSIT)")
    public ResponseEntity<ApiResponse<StockTransferResponse>> dispatch(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ResponseEntity.ok(ApiResponse.ok("Stock transfer dispatched", transferService.dispatch(id, actor)));
    }

    @PostMapping("/{id}/receive")
    @PreAuthorize("hasAuthority('TRANSFER_RECEIVE')")
    @Operation(summary = "Receive in-transit stock transfer at destination warehouse (supports partial receiving)")
    public ResponseEntity<ApiResponse<StockTransferResponse>> receive(
            @PathVariable Long id,
            @Valid @RequestBody ReceiveStockTransferRequest request,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ResponseEntity.ok(ApiResponse.ok("Stock transfer received", transferService.receive(id, request, actor)));
    }

    @PostMapping("/{id}/cancel")
    @PreAuthorize("hasAuthority('TRANSFER_CANCEL')")
    @Operation(summary = "Cancel un-dispatched stock transfer")
    public ResponseEntity<ApiResponse<StockTransferResponse>> cancel(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ResponseEntity.ok(ApiResponse.ok("Stock transfer cancelled", transferService.cancel(id, actor)));
    }
}
