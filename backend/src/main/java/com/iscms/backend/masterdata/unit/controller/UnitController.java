package com.iscms.backend.masterdata.unit.controller;

import com.iscms.backend.common.api.ApiResponse;
import com.iscms.backend.common.api.PageResponse;
import com.iscms.backend.masterdata.unit.dto.CreateUnitRequest;
import com.iscms.backend.masterdata.unit.dto.UnitResponse;
import com.iscms.backend.masterdata.unit.dto.UpdateUnitRequest;
import com.iscms.backend.masterdata.unit.service.UnitService;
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
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/units")
@RequiredArgsConstructor
@Tag(name = "Unit Management", description = "Units of measure CRUD")
public class UnitController {

    private final UnitService unitService;

    @GetMapping
    @PreAuthorize("hasAuthority('UNIT_READ')")
    @Operation(summary = "List units with search and pagination")
    public ResponseEntity<ApiResponse<PageResponse<UnitResponse>>> list(
            @RequestParam(required = false) String keyword,
            @PageableDefault(size = 20, sort = "id", direction = Sort.Direction.ASC) Pageable pageable
    ) {
        return ResponseEntity.ok(ApiResponse.ok(unitService.list(keyword, pageable)));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('UNIT_READ')")
    @Operation(summary = "Get unit by ID")
    public ResponseEntity<ApiResponse<UnitResponse>> get(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.ok(unitService.get(id)));
    }

    @PostMapping
    @PreAuthorize("hasAuthority('UNIT_MANAGE')")
    @Operation(summary = "Create unit")
    public ResponseEntity<ApiResponse<UnitResponse>> create(@Valid @RequestBody CreateUnitRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Unit created successfully", unitService.create(request)));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('UNIT_MANAGE')")
    @Operation(summary = "Update unit")
    public ResponseEntity<ApiResponse<UnitResponse>> update(
            @PathVariable Long id,
            @Valid @RequestBody UpdateUnitRequest request
    ) {
        return ResponseEntity.ok(ApiResponse.ok("Unit updated successfully", unitService.update(id, request)));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('UNIT_MANAGE')")
    @Operation(summary = "Delete unit if unreferenced")
    public ResponseEntity<ApiResponse<Void>> delete(@PathVariable Long id) {
        unitService.delete(id);
        return ResponseEntity.ok(ApiResponse.ok("Unit deleted successfully", null));
    }
}
