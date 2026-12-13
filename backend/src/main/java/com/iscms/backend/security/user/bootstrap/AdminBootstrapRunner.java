package com.iscms.backend.security.user.bootstrap;

import com.iscms.backend.common.config.AppProperties;
import com.iscms.backend.security.auth.validation.PasswordPolicy;
import com.iscms.backend.security.rbac.entity.Role;
import com.iscms.backend.security.rbac.repository.RoleRepository;
import com.iscms.backend.security.user.entity.User;
import com.iscms.backend.security.user.entity.UserStatus;
import com.iscms.backend.security.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.Set;

@Slf4j
@Component
@RequiredArgsConstructor
public class AdminBootstrapRunner implements ApplicationRunner {

    private static final String ADMIN_ROLE_CODE = "ADMIN";

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final PasswordEncoder passwordEncoder;
    private final AppProperties appProperties;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (userRepository.countUsersByRoleCode(ADMIN_ROLE_CODE) > 0) {
            return;
        }

        AppProperties.AdminBootstrapProperties adminCfg =
                appProperties.bootstrap() != null ? appProperties.bootstrap().admin() : null;
        if (adminCfg == null || !StringUtils.hasText(adminCfg.password())) {
            throw new IllegalStateException(
                    "ADMIN_PASSWORD environment variable must be provided to bootstrap the initial ADMIN user."
            );
        }
        if (!PasswordPolicy.isValid(adminCfg.password())) {
            throw new IllegalStateException("ADMIN_PASSWORD does not satisfy password policy requirements.");
        }

        Role adminRole = roleRepository.findByCode(ADMIN_ROLE_CODE)
                .orElseThrow(() -> new IllegalStateException("Default ADMIN role must exist via Flyway migration."));

        String username = StringUtils.hasText(adminCfg.username()) ? adminCfg.username().trim() : "admin";
        String email = StringUtils.hasText(adminCfg.email()) ? adminCfg.email().trim() : "admin@iscms.local";

        User admin = new User();
        admin.setUsername(username);
        admin.setEmail(email);
        admin.setPasswordHash(passwordEncoder.encode(adminCfg.password()));
        admin.setFullName("System Administrator");
        admin.setStatus(UserStatus.ACTIVE);
        admin.setRoles(Set.of(adminRole));

        userRepository.save(admin);
        log.info("Bootstrapped initial ADMIN account with username '{}'", username);
    }
}
