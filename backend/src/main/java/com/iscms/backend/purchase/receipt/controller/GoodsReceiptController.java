package com.iscms.backend.purchase.receipt.controller;

import com.iscms.backend.common.api.ApiResponse;
import com.iscms.backend.common.api.PageResponse;
import com.iscms.backend.purchase.receipt.dto.CreateGoodsReceiptRequest;
import com.iscms.backend.purchase.receipt.dto.GoodsReceiptResponse;
import com.iscms.backend.purchase.receipt.entity.GoodsReceiptStatus;
import com.iscms.backend.purchase.receipt.service.GoodsReceiptService;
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
@RequestMapping("/api/v1")
@RequiredArgsConstructor
@Tag(name = "Goods Receipt Management", description = "Warehouse receiving from approved POs with partial receipt & atomic inventory update")
public class GoodsReceiptController {

    private final GoodsReceiptService goodsReceiptService;

    @GetMapping("/receipts")
    @PreAuthorize("hasAuthority('RECEIPT_READ')")
    @Operation(summary = "List goods receipts with filtering and pagination")
    public ResponseEntity<ApiResponse<PageResponse<GoodsReceiptResponse>>> list(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Long purchaseOrderId,
            @RequestParam(required = false) Long warehouseId,
            @RequestParam(required = false) GoodsReceiptStatus status,
            @AuthenticationPrincipal UserPrincipal actor,
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                goodsReceiptService.list(keyword, purchaseOrderId, warehouseId, null, status, actor, pageable)
        ));
    }

    @GetMapping("/suppliers/{supplierId}/goods-receipts")
    @PreAuthorize("hasAuthority('SUPPLIER_READ') and hasAuthority('RECEIPT_READ')")
    @Operation(summary = "View goods receipt history for a supplier")
    public ResponseEntity<ApiResponse<PageResponse<GoodsReceiptResponse>>> listBySupplier(
            @PathVariable Long supplierId,
            @AuthenticationPrincipal UserPrincipal actor,
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                goodsReceiptService.list(null, null, null, supplierId, null, actor, pageable)
        ));
    }

    @GetMapping("/receipts/{id}")
    @PreAuthorize("hasAuthority('RECEIPT_READ')")
    @Operation(summary = "Get goods receipt details")
    public ResponseEntity<ApiResponse<GoodsReceiptResponse>> get(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ResponseEntity.ok(ApiResponse.ok(goodsReceiptService.get(id, actor)));
    }

    @PostMapping("/receipts")
    @PreAuthorize("hasAuthority('RECEIPT_CREATE')")
    @Operation(summary = "Create draft goods receipt from an approved or partially received PO")
    public ResponseEntity<ApiResponse<GoodsReceiptResponse>> create(
            @Valid @RequestBody CreateGoodsReceiptRequest request,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Goods receipt created", goodsReceiptService.create(request, actor)));
    }

    @PostMapping("/receipts/{id}/submit")
    @PreAuthorize("hasAuthority('RECEIPT_SUBMIT')")
    @Operation(summary = "Submit goods receipt for warehouse manager confirmation")
    public ResponseEntity<ApiResponse<GoodsReceiptResponse>> submit(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ResponseEntity.ok(ApiResponse.ok("Goods receipt submitted", goodsReceiptService.submit(id, actor)));
    }

    @PostMapping("/receipts/{id}/confirm")
    @PreAuthorize("hasAuthority('RECEIPT_CONFIRM')")
    @Operation(summary = "Confirm goods receipt and atomically update inventory & stock movements")
    public ResponseEntity<ApiResponse<GoodsReceiptResponse>> confirm(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ResponseEntity.ok(ApiResponse.ok("Goods receipt confirmed", goodsReceiptService.confirm(id, actor)));
    }

    @PostMapping("/receipts/{id}/cancel")
    @PreAuthorize("hasAuthority('RECEIPT_CANCEL')")
    @Operation(summary = "Cancel draft or pending goods receipt")
    public ResponseEntity<ApiResponse<GoodsReceiptResponse>> cancel(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ResponseEntity.ok(ApiResponse.ok("Goods receipt cancelled", goodsReceiptService.cancel(id, actor)));
    }
}
