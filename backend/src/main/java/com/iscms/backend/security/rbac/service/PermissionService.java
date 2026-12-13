package com.iscms.backend.security.rbac.service;

import com.iscms.backend.security.rbac.dto.PermissionGroupResponse;

import java.util.List;

public interface PermissionService {

    List<PermissionGroupResponse> listPermissionsGrouped();
}
