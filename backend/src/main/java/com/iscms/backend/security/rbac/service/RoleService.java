package com.iscms.backend.security.rbac.service;

import com.iscms.backend.security.auth.service.UserPrincipal;
import com.iscms.backend.security.rbac.dto.AssignRolePermissionsRequest;
import com.iscms.backend.security.rbac.dto.CreateRoleRequest;
import com.iscms.backend.security.rbac.dto.RoleResponse;
import com.iscms.backend.security.rbac.dto.UpdateRoleRequest;

import java.util.List;

public interface RoleService {

    List<RoleResponse> listRoles();

    RoleResponse getRole(Long id);

    RoleResponse createRole(CreateRoleRequest request, UserPrincipal actor);

    RoleResponse updateRole(Long id, UpdateRoleRequest request, UserPrincipal actor);

    void deleteRole(Long id, UserPrincipal actor);

    RoleResponse assignPermissions(Long id, AssignRolePermissionsRequest request, UserPrincipal actor);
}
