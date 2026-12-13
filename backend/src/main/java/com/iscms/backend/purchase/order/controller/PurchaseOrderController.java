package com.iscms.backend.purchase.order.controller;

import com.iscms.backend.common.api.ApiResponse;
import com.iscms.backend.common.api.PageResponse;
import com.iscms.backend.purchase.order.dto.CreatePurchaseOrderRequest;
import com.iscms.backend.purchase.order.dto.PurchaseOrderHistoryResponse;
import com.iscms.backend.purchase.order.dto.PurchaseOrderResponse;
import com.iscms.backend.purchase.order.dto.RejectPurchaseOrderRequest;
import com.iscms.backend.purchase.order.entity.PurchaseOrderStatus;
import com.iscms.backend.purchase.order.service.PurchaseOrderService;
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
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
@Tag(name = "Purchase Management", description = "Purchase Orders CRUD, maker-checker approval workflow, and supplier purchase history")
public class PurchaseOrderController {

    private final PurchaseOrderService purchaseOrderService;

    @GetMapping("/purchases")
    @PreAuthorize("hasAuthority('PURCHASE_READ')")
    @Operation(summary = "List purchase orders with search, filters, and pagination")
    public ResponseEntity<ApiResponse<PageResponse<PurchaseOrderResponse>>> list(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Long supplierId,
            @RequestParam(required = false) Long warehouseId,
            @RequestParam(required = false) PurchaseOrderStatus status,
            @AuthenticationPrincipal UserPrincipal actor,
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                purchaseOrderService.list(keyword, supplierId, warehouseId, status, actor, pageable)
        ));
    }

    @GetMapping("/suppliers/{supplierId}/purchase-orders")
    @PreAuthorize("hasAuthority('SUPPLIER_READ') and hasAuthority('PURCHASE_READ')")
    @Operation(summary = "View purchase order history for a supplier")
    public ResponseEntity<ApiResponse<PageResponse<PurchaseOrderResponse>>> listBySupplier(
            @PathVariable Long supplierId,
            @AuthenticationPrincipal UserPrincipal actor,
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                purchaseOrderService.list(null, supplierId, null, null, actor, pageable)
        ));
    }

    @GetMapping("/purchases/{id}")
    @PreAuthorize("hasAuthority('PURCHASE_READ')")
    @Operation(summary = "Get purchase order details")
    public ResponseEntity<ApiResponse<PurchaseOrderResponse>> get(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ResponseEntity.ok(ApiResponse.ok(purchaseOrderService.get(id, actor)));
    }

    @GetMapping("/purchases/{id}/history")
    @PreAuthorize("hasAuthority('PURCHASE_READ')")
    @Operation(summary = "Get purchase order approval and status transition history")
    public ResponseEntity<ApiResponse<List<PurchaseOrderHistoryResponse>>> history(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ResponseEntity.ok(ApiResponse.ok(purchaseOrderService.getHistory(id, actor)));
    }

    @PostMapping("/purchases")
    @PreAuthorize("hasAuthority('PURCHASE_CREATE')")
    @Operation(summary = "Create draft purchase order")
    public ResponseEntity<ApiResponse<PurchaseOrderResponse>> create(
            @Valid @RequestBody CreatePurchaseOrderRequest request,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Purchase order created", purchaseOrderService.create(request, actor)));
    }

    @PutMapping("/purchases/{id}")
    @PreAuthorize("hasAuthority('PURCHASE_CREATE')")
    @Operation(summary = "Update draft purchase order")
    public ResponseEntity<ApiResponse<PurchaseOrderResponse>> update(
            @PathVariable Long id,
            @Valid @RequestBody CreatePurchaseOrderRequest request,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ResponseEntity.ok(ApiResponse.ok("Purchase order updated", purchaseOrderService.update(id, request, actor)));
    }

    @PostMapping("/purchases/{id}/submit")
    @PreAuthorize("hasAuthority('PURCHASE_SUBMIT')")
    @Operation(summary = "Submit draft purchase order for approval")
    public ResponseEntity<ApiResponse<PurchaseOrderResponse>> submit(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ResponseEntity.ok(ApiResponse.ok("Purchase order submitted", purchaseOrderService.submit(id, actor)));
    }

    @PostMapping("/purchases/{id}/approve")
    @PreAuthorize("hasAuthority('PURCHASE_APPROVE')")
    @Operation(summary = "Approve pending purchase order (maker-checker enforced)")
    public ResponseEntity<ApiResponse<PurchaseOrderResponse>> approve(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ResponseEntity.ok(ApiResponse.ok("Purchase order approved", purchaseOrderService.approve(id, actor)));
    }

    @PostMapping("/purchases/{id}/reject")
    @PreAuthorize("hasAuthority('PURCHASE_APPROVE')")
    @Operation(summary = "Reject pending purchase order (maker-checker enforced)")
    public ResponseEntity<ApiResponse<PurchaseOrderResponse>> reject(
            @PathVariable Long id,
            @RequestBody(required = false) @Valid RejectPurchaseOrderRequest request,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ResponseEntity.ok(ApiResponse.ok("Purchase order rejected", purchaseOrderService.reject(id, request, actor)));
    }

    @PostMapping("/purchases/{id}/cancel")
    @PreAuthorize("hasAuthority('PURCHASE_CANCEL')")
    @Operation(summary = "Cancel purchase order if no goods receipts exist")
    public ResponseEntity<ApiResponse<PurchaseOrderResponse>> cancel(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ResponseEntity.ok(ApiResponse.ok("Purchase order cancelled", purchaseOrderService.cancel(id, actor)));
    }

    @DeleteMapping("/purchases/{id}")
    @PreAuthorize("hasAuthority('PURCHASE_CREATE')")
    @Operation(summary = "Delete draft purchase order")
    public ResponseEntity<ApiResponse<Void>> delete(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        purchaseOrderService.delete(id, actor);
        return ResponseEntity.ok(ApiResponse.ok("Purchase order deleted", null));
    }
}
