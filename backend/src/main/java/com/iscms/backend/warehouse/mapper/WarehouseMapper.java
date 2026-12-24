package com.iscms.backend.warehouse.mapper;

import com.iscms.backend.warehouse.dto.WarehouseLocationResponse;
import com.iscms.backend.warehouse.dto.WarehouseResponse;
import com.iscms.backend.warehouse.entity.Warehouse;
import com.iscms.backend.warehouse.entity.WarehouseLocation;
import org.mapstruct.Mapper;

@Mapper(componentModel = "spring")
public interface WarehouseMapper {
    WarehouseResponse toResponse(Warehouse warehouse);
    WarehouseLocationResponse toLocationResponse(WarehouseLocation location);
}
