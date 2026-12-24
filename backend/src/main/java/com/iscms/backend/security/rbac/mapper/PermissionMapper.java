package com.iscms.backend.security.rbac.mapper;

import com.iscms.backend.security.rbac.dto.PermissionResponse;
import com.iscms.backend.security.rbac.entity.Permission;
import org.mapstruct.Mapper;

@Mapper(componentModel = "spring")
public interface PermissionMapper {

    PermissionResponse toResponse(Permission permission);
}
