package com.iscms.backend.security.user.service;

import com.iscms.backend.common.api.PageResponse;
import com.iscms.backend.security.auth.service.UserPrincipal;
import com.iscms.backend.security.user.dto.AssignUserRolesRequest;
import com.iscms.backend.security.user.dto.CreateUserRequest;
import com.iscms.backend.security.user.dto.ResetPasswordRequest;
import com.iscms.backend.security.user.dto.UpdateUserRequest;
import com.iscms.backend.security.user.dto.UpdateUserStatusRequest;
import com.iscms.backend.security.user.dto.UserResponse;
import com.iscms.backend.security.user.entity.UserStatus;
import org.springframework.data.domain.Pageable;

public interface UserService {

    PageResponse<UserResponse> listUsers(String keyword, UserStatus status, String roleCode, Pageable pageable);

    UserResponse getUser(Long id);

    UserResponse createUser(CreateUserRequest request, UserPrincipal actor);

    UserResponse updateUser(Long id, UpdateUserRequest request, UserPrincipal actor);

    UserResponse updateStatus(Long id, UpdateUserStatusRequest request, UserPrincipal actor);

    UserResponse assignRoles(Long id, AssignUserRolesRequest request, UserPrincipal actor);

    void resetPassword(Long id, ResetPasswordRequest request, UserPrincipal actor);
}
