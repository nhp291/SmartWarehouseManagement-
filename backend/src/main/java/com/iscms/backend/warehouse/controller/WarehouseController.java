package com.iscms.backend.warehouse.controller;

import com.iscms.backend.common.api.ApiResponse;
import com.iscms.backend.common.api.PageResponse;
import com.iscms.backend.security.auth.service.UserPrincipal;
import com.iscms.backend.warehouse.dto.AssignWarehouseUsersRequest;
import com.iscms.backend.warehouse.dto.CreateWarehouseLocationRequest;
import com.iscms.backend.warehouse.dto.CreateWarehouseRequest;
import com.iscms.backend.warehouse.dto.UpdateWarehouseLocationRequest;
import com.iscms.backend.warehouse.dto.UpdateWarehouseRequest;
import com.iscms.backend.warehouse.dto.UpdateWarehouseStatusRequest;
import com.iscms.backend.warehouse.dto.WarehouseLocationResponse;
import com.iscms.backend.warehouse.dto.WarehouseResponse;
import com.iscms.backend.warehouse.entity.WarehouseStatus;
import com.iscms.backend.warehouse.service.WarehouseScopeService;
import com.iscms.backend.warehouse.service.WarehouseService;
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
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/warehouses")
@RequiredArgsConstructor
@Tag(name = "Warehouse Management", description = "Warehouses, storage locations, and user warehouse access scopes")
public class WarehouseController {

    private final WarehouseService warehouseService;
    private final WarehouseScopeService warehouseScopeService;

    @GetMapping
    @PreAuthorize("hasAuthority('WAREHOUSE_READ')")
    @Operation(summary = "List warehouses respecting user warehouse scope")
    public ResponseEntity<ApiResponse<PageResponse<WarehouseResponse>>> list(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) WarehouseStatus status,
            @AuthenticationPrincipal UserPrincipal actor,
            @PageableDefault(size = 20, sort = "id", direction = Sort.Direction.ASC) Pageable pageable
    ) {
        return ResponseEntity.ok(ApiResponse.ok(warehouseService.list(keyword, status, actor, pageable)));
    }

    @GetMapping("/my-scopes")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "Get restricted warehouse IDs for current user (empty means unrestricted global access)")
    public ResponseEntity<ApiResponse<List<Long>>> myScopes(@AuthenticationPrincipal UserPrincipal actor) {
        return ResponseEntity.ok(ApiResponse.ok(warehouseScopeService.getRestrictedWarehouseIds(actor)));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('WAREHOUSE_READ')")
    @Operation(summary = "Get warehouse by ID")
    public ResponseEntity<ApiResponse<WarehouseResponse>> get(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ResponseEntity.ok(ApiResponse.ok(warehouseService.get(id, actor)));
    }

    @PostMapping
    @PreAuthorize("hasAuthority('WAREHOUSE_MANAGE')")
    @Operation(summary = "Create warehouse")
    public ResponseEntity<ApiResponse<WarehouseResponse>> create(@Valid @RequestBody CreateWarehouseRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Warehouse created successfully", warehouseService.create(request)));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('WAREHOUSE_MANAGE')")
    @Operation(summary = "Update warehouse")
    public ResponseEntity<ApiResponse<WarehouseResponse>> update(
            @PathVariable Long id,
            @Valid @RequestBody UpdateWarehouseRequest request
    ) {
        return ResponseEntity.ok(ApiResponse.ok("Warehouse updated successfully", warehouseService.update(id, request)));
    }

    @PatchMapping("/{id}/status")
    @PreAuthorize("hasAuthority('WAREHOUSE_MANAGE')")
    @Operation(summary = "Activate or deactivate warehouse")
    public ResponseEntity<ApiResponse<WarehouseResponse>> updateStatus(
            @PathVariable Long id,
            @Valid @RequestBody UpdateWarehouseStatusRequest request
    ) {
        return ResponseEntity.ok(ApiResponse.ok("Warehouse status updated", warehouseService.updateStatus(id, request)));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('WAREHOUSE_MANAGE')")
    @Operation(summary = "Delete warehouse if no locations, stock, or open transactions exist")
    public ResponseEntity<ApiResponse<Void>> delete(@PathVariable Long id) {
        warehouseService.delete(id);
        return ResponseEntity.ok(ApiResponse.ok("Warehouse deleted successfully", null));
    }

    @GetMapping("/{id}/locations")
    @PreAuthorize("hasAuthority('WAREHOUSE_READ')")
    @Operation(summary = "List storage locations for a warehouse")
    public ResponseEntity<ApiResponse<List<WarehouseLocationResponse>>> listLocations(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ResponseEntity.ok(ApiResponse.ok(warehouseService.listLocations(id, actor)));
    }

    @PostMapping("/{id}/locations")
    @PreAuthorize("hasAuthority('WAREHOUSE_MANAGE')")
    @Operation(summary = "Create storage location in warehouse")
    public ResponseEntity<ApiResponse<WarehouseLocationResponse>> createLocation(
            @PathVariable Long id,
            @Valid @RequestBody CreateWarehouseLocationRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Location created successfully", warehouseService.createLocation(id, request)));
    }

    @PutMapping("/{warehouseId}/locations/{locationId}")
    @PreAuthorize("hasAuthority('WAREHOUSE_MANAGE')")
    @Operation(summary = "Update storage location")
    public ResponseEntity<ApiResponse<WarehouseLocationResponse>> updateLocation(
            @PathVariable Long warehouseId,
            @PathVariable Long locationId,
            @Valid @RequestBody UpdateWarehouseLocationRequest request
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Location updated successfully",
                warehouseService.updateLocation(warehouseId, locationId, request)
        ));
    }

    @DeleteMapping("/{warehouseId}/locations/{locationId}")
    @PreAuthorize("hasAuthority('WAREHOUSE_MANAGE')")
    @Operation(summary = "Delete storage location if unused")
    public ResponseEntity<ApiResponse<Void>> deleteLocation(
            @PathVariable Long warehouseId,
            @PathVariable Long locationId
    ) {
        warehouseService.deleteLocation(warehouseId, locationId);
        return ResponseEntity.ok(ApiResponse.ok("Location deleted successfully", null));
    }

    @GetMapping("/{id}/users")
    @PreAuthorize("hasAuthority('WAREHOUSE_SCOPE_ASSIGN')")
    @Operation(summary = "List user IDs assigned to warehouse scope")
    public ResponseEntity<ApiResponse<List<Long>>> listAssignedUsers(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.ok(warehouseService.listAssignedUsers(id)));
    }

    @PutMapping("/{id}/users")
    @PreAuthorize("hasAuthority('WAREHOUSE_SCOPE_ASSIGN')")
    @Operation(summary = "Assign user access scopes to warehouse")
    public ResponseEntity<ApiResponse<List<Long>>> assignUsers(
            @PathVariable Long id,
            @Valid @RequestBody AssignWarehouseUsersRequest request
    ) {
        return ResponseEntity.ok(ApiResponse.ok("Warehouse scope updated", warehouseService.assignUsers(id, request)));
    }
}
