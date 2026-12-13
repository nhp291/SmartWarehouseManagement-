package com.iscms.backend.security.user.service;

import java.util.Collection;
import java.util.List;

public interface UserLookupService {
    void assertUserExists(Long userId);
    void assertUsersExist(Collection<Long> userIds);
    List<Long> findActiveUserIdsByRoleCodes(Collection<String> roleCodes);
}
