package com.iscms.backend.sales.issue.controller;

import com.iscms.backend.common.api.ApiResponse;
import com.iscms.backend.common.api.PageResponse;
import com.iscms.backend.sales.issue.dto.CreateGoodsIssueRequest;
import com.iscms.backend.sales.issue.dto.GoodsIssueResponse;
import com.iscms.backend.sales.issue.entity.GoodsIssueStatus;
import com.iscms.backend.sales.issue.service.GoodsIssueService;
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
@RequestMapping("/api/v1/issues")
@RequiredArgsConstructor
@Tag(name = "Goods Issue Management", description = "Outbound goods issue from approved sales orders with atomic stock deduction")
public class GoodsIssueController {

    private final GoodsIssueService goodsIssueService;

    @GetMapping
    @PreAuthorize("hasAuthority('ISSUE_READ')")
    @Operation(summary = "List goods issues with filtering and pagination")
    public ResponseEntity<ApiResponse<PageResponse<GoodsIssueResponse>>> list(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Long salesOrderId,
            @RequestParam(required = false) Long warehouseId,
            @RequestParam(required = false) GoodsIssueStatus status,
            @AuthenticationPrincipal UserPrincipal actor,
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                goodsIssueService.list(keyword, salesOrderId, warehouseId, status, actor, pageable)
        ));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('ISSUE_READ')")
    @Operation(summary = "Get goods issue details")
    public ResponseEntity<ApiResponse<GoodsIssueResponse>> get(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ResponseEntity.ok(ApiResponse.ok(goodsIssueService.get(id, actor)));
    }

    @PostMapping
    @PreAuthorize("hasAuthority('ISSUE_CREATE')")
    @Operation(summary = "Create draft goods issue from approved sales order")
    public ResponseEntity<ApiResponse<GoodsIssueResponse>> create(
            @Valid @RequestBody CreateGoodsIssueRequest request,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Goods issue created", goodsIssueService.create(request, actor)));
    }

    @PostMapping("/{id}/submit")
    @PreAuthorize("hasAuthority('ISSUE_SUBMIT')")
    @Operation(summary = "Submit goods issue for warehouse manager confirmation")
    public ResponseEntity<ApiResponse<GoodsIssueResponse>> submit(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ResponseEntity.ok(ApiResponse.ok("Goods issue submitted", goodsIssueService.submit(id, actor)));
    }

    @PostMapping("/{id}/confirm")
    @PreAuthorize("hasAuthority('ISSUE_CONFIRM')")
    @Operation(summary = "Confirm goods issue and atomically deduct stock & record movement")
    public ResponseEntity<ApiResponse<GoodsIssueResponse>> confirm(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ResponseEntity.ok(ApiResponse.ok("Goods issue confirmed", goodsIssueService.confirm(id, actor)));
    }

    @PostMapping("/{id}/deliver")
    @PreAuthorize("hasAuthority('ISSUE_CONFIRM')")
    @Operation(summary = "Mark confirmed goods issue as delivered")
    public ResponseEntity<ApiResponse<GoodsIssueResponse>> markDelivered(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ResponseEntity.ok(ApiResponse.ok("Goods issue marked delivered", goodsIssueService.markDelivered(id, actor)));
    }

    @PostMapping("/{id}/cancel")
    @PreAuthorize("hasAuthority('ISSUE_CANCEL')")
    @Operation(summary = "Cancel draft or pending goods issue")
    public ResponseEntity<ApiResponse<GoodsIssueResponse>> cancel(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ResponseEntity.ok(ApiResponse.ok("Goods issue cancelled", goodsIssueService.cancel(id, actor)));
    }
}
