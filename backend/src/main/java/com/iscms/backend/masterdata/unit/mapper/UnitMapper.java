package com.iscms.backend.masterdata.unit.mapper;

import com.iscms.backend.masterdata.unit.dto.UnitResponse;
import com.iscms.backend.masterdata.unit.entity.Unit;
import org.mapstruct.Mapper;

@Mapper(componentModel = "spring")
public interface UnitMapper {
    UnitResponse toResponse(Unit unit);
}
