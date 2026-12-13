package com.iscms.backend.security.user.mapper;

import com.iscms.backend.security.rbac.entity.Role;
import com.iscms.backend.security.user.dto.UserResponse;
import com.iscms.backend.security.user.entity.User;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import java.util.LinkedHashSet;
import java.util.Set;
import java.util.stream.Collectors;

@Mapper(componentModel = "spring")
public interface UserMapper {

    @Mapping(target = "roles", expression = "java(mapRoleCodes(user.getRoles()))")
    UserResponse toResponse(User user);

    default Set<String> mapRoleCodes(Set<Role> roles) {
        if (roles == null || roles.isEmpty()) {
            return Set.of();
        }
        return roles.stream()
                .map(Role::getCode)
                .sorted()
                .collect(Collectors.toCollection(LinkedHashSet::new));
    }
}
