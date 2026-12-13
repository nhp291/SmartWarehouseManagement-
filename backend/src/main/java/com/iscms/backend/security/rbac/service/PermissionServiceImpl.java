package com.iscms.backend.security.rbac.service;

import com.iscms.backend.security.rbac.dto.PermissionGroupResponse;
import com.iscms.backend.security.rbac.dto.PermissionResponse;
import com.iscms.backend.security.rbac.entity.Permission;
import com.iscms.backend.security.rbac.mapper.PermissionMapper;
import com.iscms.backend.security.rbac.repository.PermissionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class PermissionServiceImpl implements PermissionService {

    private final PermissionRepository permissionRepository;
    private final PermissionMapper permissionMapper;

    @Override
    @Transactional(readOnly = true)
    public List<PermissionGroupResponse> listPermissionsGrouped() {
        List<Permission> all = permissionRepository.findAllByOrderByResourceAscCodeAsc();
        Map<String, List<PermissionResponse>> grouped = new LinkedHashMap<>();
        for (Permission permission : all) {
            grouped.computeIfAbsent(permission.getResource(), k -> new ArrayList<>())
                    .add(permissionMapper.toResponse(permission));
        }
        return grouped.entrySet().stream()
                .map(entry -> new PermissionGroupResponse(entry.getKey(), List.copyOf(entry.getValue())))
                .toList();
    }
}
