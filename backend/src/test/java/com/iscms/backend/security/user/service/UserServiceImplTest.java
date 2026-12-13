package com.iscms.backend.security.user.service;

import com.iscms.backend.common.exception.BusinessException;
import com.iscms.backend.common.exception.ConflictException;
import com.iscms.backend.security.auth.repository.RefreshTokenRepository;
import com.iscms.backend.security.auth.service.UserPrincipal;
import com.iscms.backend.security.rbac.entity.Role;
import com.iscms.backend.security.rbac.repository.RoleRepository;
import com.iscms.backend.security.user.dto.AssignUserRolesRequest;
import com.iscms.backend.security.user.dto.CreateUserRequest;
import com.iscms.backend.security.user.dto.UpdateUserStatusRequest;
import com.iscms.backend.security.user.dto.UserResponse;
import com.iscms.backend.security.user.entity.User;
import com.iscms.backend.security.user.entity.UserStatus;
import com.iscms.backend.security.user.mapper.UserMapper;
import com.iscms.backend.security.user.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mapstruct.factory.Mappers;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UserServiceImplTest {

    @Mock
    private UserRepository userRepository;
    @Mock
    private RoleRepository roleRepository;
    @Mock
    private RefreshTokenRepository refreshTokenRepository;
    @Mock
    private ApplicationEventPublisher eventPublisher;

    private PasswordEncoder passwordEncoder;
    private UserMapper userMapper;
    private UserServiceImpl userService;
    private UserPrincipal adminActor;

    @BeforeEach
    void setUp() {
        passwordEncoder = new BCryptPasswordEncoder(10);
        userMapper = Mappers.getMapper(UserMapper.class);
        userService = new UserServiceImpl(
                userRepository,
                roleRepository,
                refreshTokenRepository,
                passwordEncoder,
                userMapper,
                eventPublisher
        );

        Role adminRole = new Role();
        adminRole.setCode("ADMIN");
        User actorUser = new User();
        actorUser.setId(1L);
        actorUser.setUsername("admin");
        actorUser.setEmail("admin@iscms.local");
        actorUser.setPasswordHash("hashed");
        actorUser.setFullName("Admin");
        actorUser.setStatus(UserStatus.ACTIVE);
        actorUser.setRoles(Set.of(adminRole));
        adminActor = UserPrincipal.from(actorUser);
    }

    @Test
    void createUser_success() {
        Role viewer = new Role();
        viewer.setCode("VIEWER");

        when(userRepository.existsByUsernameIgnoreCase("john")).thenReturn(false);
        when(userRepository.existsByEmailIgnoreCase("john@iscms.local")).thenReturn(false);
        when(roleRepository.findByCodeIn(Set.of("VIEWER"))).thenReturn(List.of(viewer));
        when(userRepository.save(any(User.class))).thenAnswer(inv -> {
            User u = inv.getArgument(0);
            u.setId(10L);
            return u;
        });

        UserResponse res = userService.createUser(
                new CreateUserRequest("john", "john@iscms.local", "Pass@1234", "John Doe", null, Set.of("viewer")),
                adminActor
        );

        assertThat(res.id()).isEqualTo(10L);
        assertThat(res.username()).isEqualTo("john");
        assertThat(res.roles()).containsExactly("VIEWER");
        verify(eventPublisher).publishEvent(any(Object.class));
    }

    @Test
    void createUser_duplicateUsername_throwsConflict() {
        when(userRepository.existsByUsernameIgnoreCase("john")).thenReturn(true);

        assertThatThrownBy(() -> userService.createUser(
                new CreateUserRequest("john", "john@iscms.local", "Pass@1234", "John", null, Set.of("VIEWER")),
                adminActor
        )).isInstanceOf(ConflictException.class);
    }

    @Test
    void updateStatus_selfLock_throwsBusinessException() {
        User admin = new User();
        admin.setId(1L);
        admin.setUsername("admin");
        admin.setStatus(UserStatus.ACTIVE);
        when(userRepository.findWithRolesById(1L)).thenReturn(Optional.of(admin));

        assertThatThrownBy(() -> userService.updateStatus(1L, new UpdateUserStatusRequest(UserStatus.LOCKED), adminActor))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("own account");
    }

    @Test
    void updateStatus_lastActiveAdmin_throwsBusinessException() {
        Role adminRole = new Role();
        adminRole.setCode("ADMIN");
        User otherAdmin = new User();
        otherAdmin.setId(2L);
        otherAdmin.setUsername("admin2");
        otherAdmin.setStatus(UserStatus.ACTIVE);
        otherAdmin.setRoles(Set.of(adminRole));

        when(userRepository.findWithRolesById(2L)).thenReturn(Optional.of(otherAdmin));
        when(userRepository.countUsersByRoleCodeAndStatus("ADMIN", UserStatus.ACTIVE)).thenReturn(1L);

        assertThatThrownBy(() -> userService.updateStatus(2L, new UpdateUserStatusRequest(UserStatus.INACTIVE), adminActor))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("last active ADMIN");
    }

    @Test
    void assignRoles_removeLastActiveAdmin_throwsBusinessException() {
        Role adminRole = new Role();
        adminRole.setCode("ADMIN");
        Role viewerRole = new Role();
        viewerRole.setCode("VIEWER");

        User target = new User();
        target.setId(2L);
        target.setUsername("admin2");
        target.setStatus(UserStatus.ACTIVE);
        target.setRoles(Set.of(adminRole));

        when(userRepository.findWithRolesById(2L)).thenReturn(Optional.of(target));
        when(roleRepository.findByCodeIn(Set.of("VIEWER"))).thenReturn(List.of(viewerRole));
        when(userRepository.countUsersByRoleCodeAndStatus("ADMIN", UserStatus.ACTIVE)).thenReturn(1L);

        assertThatThrownBy(() -> userService.assignRoles(2L, new AssignUserRolesRequest(Set.of("VIEWER")), adminActor))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("last active ADMIN");
    }
}
