package com.carspares.inventory.config;

import java.util.Locale;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.password.PasswordEncoder;

import com.carspares.inventory.model.Account;
import com.carspares.inventory.model.AccountRole;
import com.carspares.inventory.repository.AccountRepository;

@Configuration
@Profile("!test")
public class AdminAccountInitializer {
    @Bean
    CommandLineRunner createConfiguredAdmin(AccountRepository accounts, PasswordEncoder passwordEncoder,
                                            @Value("${app.admin.email:}") String configuredEmail,
                                            @Value("${app.admin.password:}") String configuredPassword) {
        return args -> {
            String email = configuredEmail.trim().toLowerCase(Locale.ROOT);
            if (email.isEmpty() && configuredPassword.isEmpty()) {
                return;
            }
            if (email.isEmpty() || configuredPassword.isBlank()) {
                throw new IllegalStateException("Set both ADMIN_EMAIL and ADMIN_PASSWORD to provision the administrator account.");
            }
            if (configuredPassword.length() < 8) {
                throw new IllegalStateException("ADMIN_PASSWORD must contain at least 8 characters.");
            }
            var existing = accounts.findByEmailIgnoreCase(email);
            if (existing.isPresent()) {
                if (existing.get().getRole() != AccountRole.ADMIN) {
                    throw new IllegalStateException("The configured administrator email already belongs to a customer account.");
                }
                return;
            }
            accounts.save(new Account("Administrator", email, passwordEncoder.encode(configuredPassword), AccountRole.ADMIN));
        };
    }
}
