package com.iscms.backend.security.user.service;

import com.iscms.backend.audit.event.AuditEvent;
import com.iscms.backend.audit.event.AuditEventType;
import com.iscms.backend.common.api.PageResponse;
import com.iscms.backend.common.exception.BusinessException;
import com.iscms.backend.common.exception.ConflictException;
import com.iscms.backend.common.exception.ResourceNotFoundException;
import com.iscms.backend.security.auth.repository.RefreshTokenRepository;
import com.iscms.backend.security.auth.service.UserPrincipal;
import com.iscms.backend.security.rbac.entity.Role;
import com.iscms.backend.security.rbac.repository.RoleRepository;
import com.iscms.backend.security.user.dto.AssignUserRolesRequest;
import com.iscms.backend.security.user.dto.CreateUserRequest;
import com.iscms.backend.security.user.dto.ResetPasswordRequest;
import com.iscms.backend.security.user.dto.UpdateUserRequest;
import com.iscms.backend.security.user.dto.UpdateUserStatusRequest;
import com.iscms.backend.security.user.dto.UserResponse;
import com.iscms.backend.security.user.entity.User;
import com.iscms.backend.security.user.entity.UserStatus;
import com.iscms.backend.security.user.mapper.UserMapper;
import com.iscms.backend.security.user.repository.UserRepository;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.JoinType;
import jakarta.persistence.criteria.Predicate;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class UserServiceImpl implements UserService {

    private static final String ADMIN_ROLE_CODE = "ADMIN";
    private static final String TARGET_USER = "USER";

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final UserMapper userMapper;
    private final ApplicationEventPublisher eventPublisher;

    @Override
    @Transactional(readOnly = true)
    public PageResponse<UserResponse> listUsers(
            String keyword,
            UserStatus status,
            String roleCode,
            Pageable pageable
    ) {
        Specification<User> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (StringUtils.hasText(keyword)) {
                String pattern = "%" + keyword.trim().toLowerCase(Locale.ROOT) + "%";
                predicates.add(cb.or(
                        cb.like(cb.lower(root.get("username")), pattern),
                        cb.like(cb.lower(root.get("email")), pattern),
                        cb.like(cb.lower(root.get("fullName")), pattern)
                ));
            }
            if (status != null) {
                predicates.add(cb.equal(root.get("status"), status));
            }
            if (StringUtils.hasText(roleCode)) {
                query.distinct(true);
                Join<User, Role> roleJoin = root.join("roles", JoinType.INNER);
                predicates.add(cb.equal(roleJoin.get("code"), roleCode.trim().toUpperCase(Locale.ROOT)));
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };

        Page<UserResponse> page = userRepository.findAll(spec, pageable).map(userMapper::toResponse);
        return PageResponse.from(page);
    }

    @Override
    @Transactional(readOnly = true)
    public UserResponse getUser(Long id) {
        User user = userRepository.findWithRolesById(id)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + id));
        return userMapper.toResponse(user);
    }

    @Override
    @Transactional
    public UserResponse createUser(CreateUserRequest request, UserPrincipal actor) {
        String username = request.username().trim();
        String email = request.email().trim();

        if (userRepository.existsByUsernameIgnoreCase(username)) {
            throw new ConflictException("Username '" + username + "' is already in use");
        }
        if (userRepository.existsByEmailIgnoreCase(email)) {
            throw new ConflictException("Email '" + email + "' is already in use");
        }

        Set<Role> roles = resolveRoles(request.roleCodes());

        User user = new User();
        user.setUsername(username);
        user.setEmail(email);
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.setFullName(request.fullName().trim());
        user.setPhone(StringUtils.hasText(request.phone()) ? request.phone().trim() : null);
        user.setStatus(UserStatus.ACTIVE);
        user.setRoles(roles);

        User saved = userRepository.save(user);
        eventPublisher.publishEvent(AuditEvent.success(
                AuditEventType.USER_CREATE,
                actor.getId(),
                actor.getUsername(),
                TARGET_USER,
                String.valueOf(saved.getId()),
                "Created user '" + saved.getUsername() + "'"
        ));
        return userMapper.toResponse(saved);
    }

    @Override
    @Transactional
    public UserResponse updateUser(Long id, UpdateUserRequest request, UserPrincipal actor) {
        User user = userRepository.findWithRolesById(id)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + id));

        String email = request.email().trim();
        if (userRepository.existsByEmailIgnoreCaseAndIdNot(email, id)) {
            throw new ConflictException("Email '" + email + "' is already in use");
        }

        user.setEmail(email);
        user.setFullName(request.fullName().trim());
        user.setPhone(StringUtils.hasText(request.phone()) ? request.phone().trim() : null);

        User saved = userRepository.save(user);
        eventPublisher.publishEvent(AuditEvent.success(
                AuditEventType.USER_UPDATE,
                actor.getId(),
                actor.getUsername(),
                TARGET_USER,
                String.valueOf(saved.getId()),
                "Updated user profile for '" + saved.getUsername() + "'"
        ));
        return userMapper.toResponse(saved);
    }

    @Override
    @Transactional
    public UserResponse updateStatus(Long id, UpdateUserStatusRequest request, UserPrincipal actor) {
        User user = userRepository.findWithRolesById(id)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + id));

        UserStatus newStatus = request.status();
        if (id.equals(actor.getId()) && newStatus != UserStatus.ACTIVE) {
            throw new BusinessException("You cannot lock or deactivate your own account");
        }

        if (isAdminUser(user) && user.getStatus() == UserStatus.ACTIVE && newStatus != UserStatus.ACTIVE) {
            long activeAdmins = userRepository.countUsersByRoleCodeAndStatus(ADMIN_ROLE_CODE, UserStatus.ACTIVE);
            if (activeAdmins <= 1) {
                throw new BusinessException("Cannot lock or deactivate the last active ADMIN account");
            }
        }

        user.setStatus(newStatus);
        if (newStatus == UserStatus.ACTIVE) {
            user.setFailedLoginAttempts(0);
            user.setLastFailedLoginAt(null);
            user.setLockedUntil(null);
        } else {
            refreshTokenRepository.revokeAllActiveByUserId(user.getId(), Instant.now());
        }

        User saved = userRepository.save(user);
        eventPublisher.publishEvent(AuditEvent.success(
                AuditEventType.USER_STATUS_CHANGE,
                actor.getId(),
                actor.getUsername(),
                TARGET_USER,
                String.valueOf(saved.getId()),
                "Changed status of '" + saved.getUsername() + "' to " + newStatus
        ));
        return userMapper.toResponse(saved);
    }

    @Override
    @Transactional
    public UserResponse assignRoles(Long id, AssignUserRolesRequest request, UserPrincipal actor) {
        User user = userRepository.findWithRolesById(id)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + id));

        Set<Role> newRoles = resolveRoles(request.roleCodes());
        boolean currentlyAdmin = isAdminUser(user);
        boolean willRemainAdmin = newRoles.stream().anyMatch(r -> ADMIN_ROLE_CODE.equals(r.getCode()));

        if (currentlyAdmin && !willRemainAdmin && user.getStatus() == UserStatus.ACTIVE) {
            long activeAdmins = userRepository.countUsersByRoleCodeAndStatus(ADMIN_ROLE_CODE, UserStatus.ACTIVE);
            if (activeAdmins <= 1) {
                throw new BusinessException("Cannot remove ADMIN role from the last active ADMIN account");
            }
        }

        user.setRoles(newRoles);
        User saved = userRepository.save(user);

        String assignedCodes = newRoles.stream().map(Role::getCode).sorted().collect(Collectors.joining(","));
        eventPublisher.publishEvent(AuditEvent.success(
                AuditEventType.USER_ROLE_CHANGE,
                actor.getId(),
                actor.getUsername(),
                TARGET_USER,
                String.valueOf(saved.getId()),
                "Assigned roles [" + assignedCodes + "] to '" + saved.getUsername() + "'"
        ));
        return userMapper.toResponse(saved);
    }

    @Override
    @Transactional
    public void resetPassword(Long id, ResetPasswordRequest request, UserPrincipal actor) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + id));

        user.setPasswordHash(passwordEncoder.encode(request.newPassword()));
        user.setFailedLoginAttempts(0);
        user.setLastFailedLoginAt(null);
        user.setLockedUntil(null);
        userRepository.save(user);
        refreshTokenRepository.revokeAllActiveByUserId(user.getId(), Instant.now());

        eventPublisher.publishEvent(AuditEvent.success(
                AuditEventType.USER_PASSWORD_RESET,
                actor.getId(),
                actor.getUsername(),
                TARGET_USER,
                String.valueOf(user.getId()),
                "Admin reset password for '" + user.getUsername() + "'"
        ));
    }

    private Set<Role> resolveRoles(Set<String> rawCodes) {
        Set<String> normalized = rawCodes.stream()
                .map(code -> code.trim().toUpperCase(Locale.ROOT))
                .collect(Collectors.toSet());
        List<Role> found = roleRepository.findByCodeIn(normalized);
        if (found.size() != normalized.size()) {
            Set<String> foundCodes = found.stream().map(Role::getCode).collect(Collectors.toSet());
            List<String> missing = normalized.stream().filter(c -> !foundCodes.contains(c)).sorted().toList();
            throw new ResourceNotFoundException("Roles not found: " + String.join(", ", missing));
        }
        return new HashSet<>(found);
    }

    private boolean isAdminUser(User user) {
        return user.getRoles().stream().anyMatch(r -> ADMIN_ROLE_CODE.equals(r.getCode()));
    }
}
