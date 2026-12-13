package com.iscms.backend.security.rbac.mapper;

import com.iscms.backend.security.rbac.dto.RoleResponse;
import com.iscms.backend.security.rbac.entity.Permission;
import com.iscms.backend.security.rbac.entity.Role;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import java.util.LinkedHashSet;
import java.util.Set;
import java.util.stream.Collectors;

@Mapper(componentModel = "spring")
public interface RoleMapper {

    @Mapping(target = "permissions", expression = "java(mapPermissionCodes(role.getPermissions()))")
    RoleResponse toResponse(Role role);

    default Set<String> mapPermissionCodes(Set<Permission> permissions) {
        if (permissions == null || permissions.isEmpty()) {
            return Set.of();
        }
        return permissions.stream()
                .map(Permission::getCode)
                .sorted()
                .collect(Collectors.toCollection(LinkedHashSet::new));
    }
}
