package com.example.webApplication.Configuration;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import com.example.webApplication.Entity.AccountStatus;
import com.example.webApplication.Entity.User;
import com.example.webApplication.Entity.UserRoleStatus;
import com.example.webApplication.Repository.UserRepo;

/**
 * Seeds the 3 verified demo accounts (ADMIN, STAFF, CUSTOMER) when running with profile "demo"
 * and {@code app.demo.enabled=true}.
 */
@Component
@Order(1)
@Profile("demo")
@ConditionalOnProperty(name = "app.demo.enabled", havingValue = "true")
public class DemoUserSeeder implements ApplicationRunner {
    private static final Logger log = LoggerFactory.getLogger(DemoUserSeeder.class);

    private final UserRepo userRepo;
    private final PasswordEncoder passwordEncoder;

    @Value("${app.demo.seed-password:}")
    private String demoPassword;

    public DemoUserSeeder(UserRepo userRepo, PasswordEncoder passwordEncoder) {
        this.userRepo = userRepo;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (!StringUtils.hasText(demoPassword)) {
            log.error("DemoUserSeeder is enabled (profile=demo, app.demo.enabled=true) but app.demo.seed-password is unset.");
            throw new IllegalStateException("app.demo.seed-password must be configured when demo seeding is enabled");
        }
        seedIfMissing("admin@welo.vn", "0900000001", "Admin", UserRoleStatus.ADMIN);
        seedIfMissing("staff@welo.vn", "0900000002", "Nhan Vien WELO", UserRoleStatus.STAFF);
        seedIfMissing("customer@welo.vn", "0900000003", "Khach Hang Mau", UserRoleStatus.CUSTOMER);
    }

    private void seedIfMissing(String email, String phone, String fullName, UserRoleStatus role) {
        if (userRepo.countAnyByEmailOrPhone(email, phone) > 0) {
            return;
        }
        User user = new User();
        user.setEmail(email);
        user.setPhone(phone);
        user.setFullName(fullName);
        user.setPasswordHash(passwordEncoder.encode(demoPassword));
        user.setRole(role);
        user.setAccountStatus(AccountStatus.ACTIVE);
        user.setEmailVerified(true);
        userRepo.save(user);
        log.info("Seeded demo {} account: {}", role, email);
    }
}
