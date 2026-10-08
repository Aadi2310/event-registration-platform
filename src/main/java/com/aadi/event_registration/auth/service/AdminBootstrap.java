package com.aadi.event_registration.auth.service;

import com.aadi.event_registration.auth.entity.User;
import com.aadi.event_registration.auth.repository.UserRepository;
import com.aadi.event_registration.common.enums.Role;
import com.aadi.event_registration.config.AppProperties;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;
import java.time.Clock;

@Component
public class AdminBootstrap implements CommandLineRunner {
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final AppProperties properties;
    private final Clock clock;

    public AdminBootstrap(UserRepository userRepository, PasswordEncoder passwordEncoder, AppProperties properties, Clock clock) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.properties = properties;
        this.clock = clock;
    }

    @Override
    @Transactional
    public void run(String... args) {
        String email = properties.admin().bootstrapEmail();
        String password = properties.admin().bootstrapPassword();
        if (email == null || email.isBlank() || password == null || password.isBlank()
                || userRepository.existsByRole(Role.ADMIN)) return;
        User admin = User.builder()
                .name("Administrator")
                .email(email.trim().toLowerCase(Locale.ROOT))
                .password(passwordEncoder.encode(password))
                .role(Role.ADMIN)
                .isVerified(true)
                .isActive(true)
                .createdAt(clock.instant())
                .build();
        userRepository.save(admin);
    }
}
