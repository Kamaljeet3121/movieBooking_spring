package com.example.moviebooking.config;

import com.example.moviebooking.entity.Role;
import com.example.moviebooking.entity.UserAccount;
import com.example.moviebooking.repository.UserAccountRepository;
import java.util.Locale;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

/**
 * Optional development-only admin account. Disabled by default; never ships a
 * hardcoded production credential.
 */
@Component
@ConditionalOnProperty(name = "app.seed-admin.enabled", havingValue = "true")
public class AdminSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminSeeder.class);

    private final UserAccountRepository userAccountRepository;
    private final PasswordEncoder passwordEncoder;
    private final String email;
    private final String password;

    public AdminSeeder(UserAccountRepository userAccountRepository,
                       PasswordEncoder passwordEncoder,
                       @Value("${app.seed-admin.email:}") String email,
                       @Value("${app.seed-admin.password:}") String password) {
        this.userAccountRepository = userAccountRepository;
        this.passwordEncoder = passwordEncoder;
        this.email = email;
        this.password = password;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (!StringUtils.hasText(email) || !StringUtils.hasText(password)) {
            log.warn("Admin seeding is enabled but ADMIN_EMAIL or ADMIN_PASSWORD is missing; skipping");
            return;
        }
        String normalized = email.trim().toLowerCase(Locale.ROOT);
        if (userAccountRepository.existsByEmailIgnoreCase(normalized)) {
            return;
        }
        userAccountRepository.save(
                new UserAccount("Administrator", normalized, passwordEncoder.encode(password), Role.ADMIN));
        log.info("Seeded development administrator account {}", normalized);
    }
}
