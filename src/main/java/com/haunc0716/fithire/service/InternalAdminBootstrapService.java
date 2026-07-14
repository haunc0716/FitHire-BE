package com.haunc0716.fithire.service;

import com.haunc0716.fithire.configuration.AuthProperties;
import com.haunc0716.fithire.entity.User;
import com.haunc0716.fithire.enums.Role;
import com.haunc0716.fithire.enums.UserStatus;
import com.haunc0716.fithire.repository.UserRepository;
import java.util.Locale;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Component
@RequiredArgsConstructor
public class InternalAdminBootstrapService implements ApplicationRunner {

    private final UserRepository userRepository;
    private final AuthProperties authProperties;
    private final PasswordEncoder passwordEncoder;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        String adminEmail = authProperties.getInternalAdmin().getEmail().trim().toLowerCase(Locale.ROOT);
        String adminPassword = authProperties.getInternalAdmin().getPassword();

        userRepository.findByEmailIgnoreCase(adminEmail)
                .ifPresentOrElse(existing -> {
                    existing.setRole(Role.ADMIN);
                    if (existing.getStatus() == null) {
                        existing.setStatus(UserStatus.ACTIVE);
                    }
                    if (existing.getEmailVerified() == null || !existing.getEmailVerified()) {
                        existing.setEmailVerified(true);
                    }
                    if (!StringUtils.hasText(existing.getPasswordHash()) && StringUtils.hasText(adminPassword)) {
                        existing.setPasswordHash(passwordEncoder.encode(adminPassword));
                    }
                }, () -> userRepository.save(User.builder()
                        .email(adminEmail)
                        .fullName(authProperties.getInternalAdmin().getFullName().trim())
                        .passwordHash(StringUtils.hasText(adminPassword)
                                ? passwordEncoder.encode(adminPassword)
                                : null)
                        .role(Role.ADMIN)
                        .status(UserStatus.ACTIVE)
                        .emailVerified(true)
                        .build()));
    }
}
