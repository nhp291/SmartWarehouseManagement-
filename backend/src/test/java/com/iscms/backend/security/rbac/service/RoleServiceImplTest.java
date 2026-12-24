package com.iscms.backend.security.rbac.service;

import com.iscms.backend.common.exception.BusinessException;
import com.iscms.backend.common.exception.ConflictException;
import com.iscms.backend.security.auth.service.UserPrincipal;
import com.iscms.backend.security.rbac.dto.AssignRolePermissionsRequest;
import com.iscms.backend.security.rbac.dto.CreateRoleRequest;
import com.iscms.backend.security.rbac.entity.Permission;
import com.iscms.backend.security.rbac.entity.Role;
import com.iscms.backend.security.rbac.mapper.RoleMapper;
import com.iscms.backend.security.rbac.repository.PermissionRepository;
import com.iscms.backend.security.rbac.repository.RoleRepository;
import com.iscms.backend.security.user.entity.User;
import com.iscms.backend.security.user.entity.UserStatus;
import com.iscms.backend.security.user.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mapstruct.factory.Mappers;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RoleServiceImplTest {

    @Mock
    private RoleRepository roleRepository;
    @Mock
    private PermissionRepository permissionRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private ApplicationEventPublisher eventPublisher;

    private RoleServiceImpl roleService;
    private UserPrincipal adminActor;

    @BeforeEach
    void setUp() {
        RoleMapper roleMapper = Mappers.getMapper(RoleMapper.class);
        roleService = new RoleServiceImpl(roleRepository, permissionRepository, userRepository, roleMapper, eventPublisher);

        User actor = new User();
        actor.setId(1L);
        actor.setUsername("admin");
        actor.setEmail("admin@iscms.local");
        actor.setPasswordHash("hashed");
        actor.setFullName("Admin");
        actor.setStatus(UserStatus.ACTIVE);
        adminActor = UserPrincipal.from(actor);
    }

    @Test
    void createRole_duplicateCode_throwsConflict() {
        when(roleRepository.existsByCode("CUSTOM_ROLE")).thenReturn(true);

        assertThatThrownBy(() -> roleService.createRole(
                new CreateRoleRequest("custom_role", "Custom", null, Set.of()),
                adminActor
        )).isInstanceOf(ConflictException.class);
    }

    @Test
    void deleteRole_systemRole_throwsBusinessException() {
        Role role = new Role();
        role.setId(1L);
        role.setCode("ADMIN");
        role.setSystem(true);
        when(roleRepository.findById(1L)).thenReturn(Optional.of(role));

        assertThatThrownBy(() -> roleService.deleteRole(1L, adminActor))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("System role");
    }

    @Test
    void deleteRole_assignedToUsers_throwsConflict() {
        Role role = new Role();
        role.setId(10L);
        role.setCode("CUSTOM_ROLE");
        role.setSystem(false);
        when(roleRepository.findById(10L)).thenReturn(Optional.of(role));
        when(userRepository.countUsersByRoleCode("CUSTOM_ROLE")).thenReturn(2L);

        assertThatThrownBy(() -> roleService.deleteRole(10L, adminActor))
                .isInstanceOf(ConflictException.class);
    }

    @Test
    void assignPermissions_removingCoreAdminPermission_throwsBusinessException() {
        Role adminRole = new Role();
        adminRole.setId(1L);
        adminRole.setCode("ADMIN");
        adminRole.setSystem(true);

        Permission userRead = new Permission();
        userRead.setCode("USER_READ");

        when(roleRepository.findWithPermissionsById(1L)).thenReturn(Optional.of(adminRole));
        when(permissionRepository.findByCodeIn(Set.of("USER_READ"))).thenReturn(List.of(userRead));

        assertThatThrownBy(() -> roleService.assignPermissions(
                1L,
                new AssignRolePermissionsRequest(Set.of("USER_READ")),
                adminActor
        )).isInstanceOf(BusinessException.class)
                .hasMessageContaining("core administrative permissions");
    }
}
