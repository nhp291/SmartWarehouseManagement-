package com.iscms.backend.security.user.repository;

import com.iscms.backend.security.user.entity.User;
import com.iscms.backend.security.user.entity.UserStatus;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long>, JpaSpecificationExecutor<User> {

    @Query("SELECT DISTINCT u.id FROM User u JOIN u.roles r WHERE r.code IN :roleCodes AND u.status = :status")
    List<Long> findUserIdsByRoleCodesAndStatus(@Param("roleCodes") Collection<String> roleCodes, @Param("status") UserStatus status);

    @EntityGraph(attributePaths = {"roles", "roles.permissions"})
    @Query("SELECT u FROM User u WHERE LOWER(u.username) = LOWER(:identifier) OR LOWER(u.email) = LOWER(:identifier)")
    Optional<User> findByUsernameOrEmailWithAuthorities(@Param("identifier") String identifier);

    @EntityGraph(attributePaths = {"roles", "roles.permissions"})
    Optional<User> findWithRolesById(Long id);

    boolean existsByUsernameIgnoreCase(String username);

    boolean existsByEmailIgnoreCase(String email);

    boolean existsByUsernameIgnoreCaseAndIdNot(String username, Long id);

    boolean existsByEmailIgnoreCaseAndIdNot(String email, Long id);

    @Query("SELECT COUNT(DISTINCT u.id) FROM User u JOIN u.roles r WHERE r.code = :roleCode")
    long countUsersByRoleCode(@Param("roleCode") String roleCode);

    @Query("SELECT COUNT(DISTINCT u.id) FROM User u JOIN u.roles r WHERE r.code = :roleCode AND u.status = :status")
    long countUsersByRoleCodeAndStatus(@Param("roleCode") String roleCode, @Param("status") UserStatus status);
}
