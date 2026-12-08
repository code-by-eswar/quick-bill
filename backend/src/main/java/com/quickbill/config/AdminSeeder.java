package com.quickbill.config;

import lombok.RequiredArgsConstructor;
import com.quickbill.user.entity.Role;
import com.quickbill.user.entity.User;
import com.quickbill.user.repository.UserRepository;
import com.quickbill.user.entity.User;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class AdminSeeder implements CommandLineRunner {

    private static final Logger log =
            LoggerFactory.getLogger(AdminSeeder.class);
private final UserRepository userRepository;
private final PasswordEncoder passwordEncoder;
    @Override
    public void run(String... args) throws Exception {

      log.info("Admin seeder started...");
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    boolean adminExists =
            userRepository.existsByRole(Role.ADMIN);
    @Value("${app.admin.name:QuickBill Admin}")
    private String adminName;

    if (adminExists) {
    @Value("${app.admin.email:}")
    private String adminEmail;

        log.info("Admin already exists. Seeder skipped.");
    @Value("${app.admin.phone:}")
    private String adminPhone;

    }
    else {
    @Value("${app.admin.password:}")
    private String adminPassword;

    log.info("No admin found. Creating default admin...");
    @Override
    public void run(String... args) {
        if (userRepository.existsByRole(Role.ADMIN)) {
            log.debug("Admin already exists. Seeder skipped.");
            return;
        }

    User admin = User.builder()
            .fullName("Nene owner")
            .email("admin@quickbill.com")
            .phone("9705261019")
            .passwordHash(
                    passwordEncoder.encode("Admin@0226")
            )
            .role(Role.ADMIN)
            .isActive(true)
            .build();
        if (isBlank(adminEmail) || isBlank(adminPhone) || isBlank(adminPassword)) {
            log.warn("No admin exists and app.admin.* credentials are not configured; skipping default admin seeding.");
            return;
        }

    userRepository.save(admin);
        User admin = User.builder()
                .fullName(adminName.trim())
                .email(adminEmail.trim().toLowerCase())
                .phone(adminPhone.trim())
                .passwordHash(passwordEncoder.encode(adminPassword))
                .role(Role.ADMIN)
                .isActive(true)
                .build();

    log.info("Default admin created successfully");
        userRepository.save(admin);
        log.info("Default admin created for email: {}", admin.getEmail());
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
}
}