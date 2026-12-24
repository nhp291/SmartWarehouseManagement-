package com.iscms.backend.masterdata.supplier.mapper;

import com.iscms.backend.masterdata.supplier.dto.SupplierResponse;
import com.iscms.backend.masterdata.supplier.entity.Supplier;
import org.mapstruct.Mapper;

@Mapper(componentModel = "spring")
public interface SupplierMapper {
    SupplierResponse toResponse(Supplier supplier);
}
