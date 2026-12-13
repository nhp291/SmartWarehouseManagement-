package com.iscms.backend.security.user.service;

import java.util.Collection;

public interface UserLookupService {
    void assertUserExists(Long userId);
    void assertUsersExist(Collection<Long> userIds);
}
