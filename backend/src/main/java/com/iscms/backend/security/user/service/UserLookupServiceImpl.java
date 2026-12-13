package com.iscms.backend.security.user.service;

import com.iscms.backend.common.exception.ResourceNotFoundException;
import com.iscms.backend.security.user.entity.UserStatus;
import com.iscms.backend.security.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class UserLookupServiceImpl implements UserLookupService {

    private final UserRepository userRepository;

    @Override
    @Transactional(readOnly = true)
    public void assertUserExists(Long userId) {
        if (!userRepository.existsById(userId)) {
            throw new ResourceNotFoundException("User not found with id: " + userId);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public void assertUsersExist(Collection<Long> userIds) {
        if (userIds == null || userIds.isEmpty()) {
            return;
        }
        Set<Long> uniqueIds = new HashSet<>(userIds);
        long foundCount = userRepository.findAllById(uniqueIds).size();
        if (foundCount != uniqueIds.size()) {
            throw new ResourceNotFoundException("One or more specified user IDs do not exist");
        }
    }

    @Override
    @Transactional(readOnly = true)
    public List<Long> findActiveUserIdsByRoleCodes(Collection<String> roleCodes) {
        if (roleCodes == null || roleCodes.isEmpty()) {
            return List.of();
        }
        return userRepository.findUserIdsByRoleCodesAndStatus(roleCodes, UserStatus.ACTIVE);
    }
}
