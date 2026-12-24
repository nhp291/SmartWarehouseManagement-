package com.iscms.backend.security.rbac.service;

import com.iscms.backend.audit.event.AuditEvent;
import com.iscms.backend.audit.event.AuditEventType;
import com.iscms.backend.common.exception.BusinessException;
import com.iscms.backend.common.exception.ConflictException;
import com.iscms.backend.common.exception.ResourceNotFoundException;
import com.iscms.backend.security.auth.service.UserPrincipal;
import com.iscms.backend.security.rbac.dto.AssignRolePermissionsRequest;
import com.iscms.backend.security.rbac.dto.CreateRoleRequest;
import com.iscms.backend.security.rbac.dto.RoleResponse;
import com.iscms.backend.security.rbac.dto.UpdateRoleRequest;
import com.iscms.backend.security.rbac.entity.Permission;
import com.iscms.backend.security.rbac.entity.Role;
import com.iscms.backend.security.rbac.mapper.RoleMapper;
import com.iscms.backend.security.rbac.repository.PermissionRepository;
import com.iscms.backend.security.rbac.repository.RoleRepository;
import com.iscms.backend.security.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class RoleServiceImpl implements RoleService {

    private static final String ADMIN_ROLE_CODE = "ADMIN";
    private static final String TARGET_ROLE = "ROLE";
    private static final Set<String> CORE_ADMIN_PERMISSIONS = Set.of(
            "USER_READ", "USER_LOCK", "USER_ROLE_ASSIGN", "ROLE_READ", "ROLE_MANAGE", "PERMISSION_READ"
    );

    private final RoleRepository roleRepository;
    private final PermissionRepository permissionRepository;
    private final UserRepository userRepository;
    private final RoleMapper roleMapper;
    private final ApplicationEventPublisher eventPublisher;

    @Override
    @Transactional(readOnly = true)
    public List<RoleResponse> listRoles() {
        return roleRepository.findAllByOrderByIdAsc().stream()
                .map(roleMapper::toResponse)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public RoleResponse getRole(Long id) {
        Role role = roleRepository.findWithPermissionsById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Role not found with id: " + id));
        return roleMapper.toResponse(role);
    }

    @Override
    @Transactional
    public RoleResponse createRole(CreateRoleRequest request, UserPrincipal actor) {
        String code = request.code().trim().toUpperCase(Locale.ROOT);
        if (roleRepository.existsByCode(code)) {
            throw new ConflictException("Role code '" + code + "' already exists");
        }

        Set<Permission> permissions = resolvePermissions(request.permissionCodes());

        Role role = new Role();
        role.setCode(code);
        role.setName(request.name().trim());
        role.setDescription(StringUtils.hasText(request.description()) ? request.description().trim() : null);
        role.setSystem(false);
        role.setPermissions(permissions);

        Role saved = roleRepository.save(role);
        eventPublisher.publishEvent(AuditEvent.success(
                AuditEventType.ROLE_CREATE,
                actor.getId(),
                actor.getUsername(),
                TARGET_ROLE,
                String.valueOf(saved.getId()),
                "Created role '" + saved.getCode() + "'"
        ));
        return roleMapper.toResponse(saved);
    }

    @Override
    @Transactional
    public RoleResponse updateRole(Long id, UpdateRoleRequest request, UserPrincipal actor) {
        Role role = roleRepository.findWithPermissionsById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Role not found with id: " + id));

        role.setName(request.name().trim());
        role.setDescription(StringUtils.hasText(request.description()) ? request.description().trim() : null);

        Role saved = roleRepository.save(role);
        eventPublisher.publishEvent(AuditEvent.success(
                AuditEventType.ROLE_UPDATE,
                actor.getId(),
                actor.getUsername(),
                TARGET_ROLE,
                String.valueOf(saved.getId()),
                "Updated role '" + saved.getCode() + "'"
        ));
        return roleMapper.toResponse(saved);
    }

    @Override
    @Transactional
    public void deleteRole(Long id, UserPrincipal actor) {
        Role role = roleRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Role not found with id: " + id));

        if (role.isSystem()) {
            throw new BusinessException("System role '" + role.getCode() + "' cannot be deleted");
        }
        long assignedUsers = userRepository.countUsersByRoleCode(role.getCode());
        if (assignedUsers > 0) {
            throw new ConflictException("Role '" + role.getCode() + "' is currently assigned to " + assignedUsers + " user(s)");
        }

        roleRepository.delete(role);
        eventPublisher.publishEvent(AuditEvent.success(
                AuditEventType.ROLE_DELETE,
                actor.getId(),
                actor.getUsername(),
                TARGET_ROLE,
                String.valueOf(id),
                "Deleted role '" + role.getCode() + "'"
        ));
    }

    @Override
    @Transactional
    public RoleResponse assignPermissions(Long id, AssignRolePermissionsRequest request, UserPrincipal actor) {
        Role role = roleRepository.findWithPermissionsById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Role not found with id: " + id));

        Set<Permission> permissions = resolvePermissions(request.permissionCodes());
        Set<String> resolvedCodes = permissions.stream().map(Permission::getCode).collect(Collectors.toSet());

        if (ADMIN_ROLE_CODE.equals(role.getCode()) && !resolvedCodes.containsAll(CORE_ADMIN_PERMISSIONS)) {
            throw new BusinessException("Cannot remove core administrative permissions from ADMIN role");
        }

        role.setPermissions(permissions);
        Role saved = roleRepository.save(role);

        String permList = resolvedCodes.stream().sorted().collect(Collectors.joining(","));
        eventPublisher.publishEvent(AuditEvent.success(
                AuditEventType.ROLE_PERMISSION_CHANGE,
                actor.getId(),
                actor.getUsername(),
                TARGET_ROLE,
                String.valueOf(saved.getId()),
                "Updated permissions [" + permList + "] for role '" + saved.getCode() + "'"
        ));
        return roleMapper.toResponse(saved);
    }

    private Set<Permission> resolvePermissions(Set<String> rawCodes) {
        if (rawCodes == null || rawCodes.isEmpty()) {
            return new HashSet<>();
        }
        Set<String> normalized = rawCodes.stream()
                .map(code -> code.trim().toUpperCase(Locale.ROOT))
                .collect(Collectors.toSet());
        List<Permission> found = permissionRepository.findByCodeIn(normalized);
        if (found.size() != normalized.size()) {
            Set<String> foundCodes = found.stream().map(Permission::getCode).collect(Collectors.toSet());
            List<String> missing = normalized.stream().filter(c -> !foundCodes.contains(c)).sorted().toList();
            throw new ResourceNotFoundException("Permissions not found: " + String.join(", ", missing));
        }
        return new HashSet<>(found);
    }
}
