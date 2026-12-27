package badr.toubani.accountservice.config;

import badr.toubani.accountservice.clients.CustomerRestClient;
import badr.toubani.accountservice.service.AccountService;
import badr.toubani.common.security.ResourceServerConfig;
import org.springframework.boot.CommandLineRunner;
import org.springframework.cloud.openfeign.EnableFeignClients;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;

@Configuration
@EnableFeignClients(clients = CustomerRestClient.class)
@Import(ResourceServerConfig.class)
public class AccountServiceConfig {

    /** Un compte courant et un compte epargne pour les deux clients de demonstration (ids 1 et 2). */
    @Bean
    CommandLineRunner demoAccounts(AccountService accounts) {
        return args -> {
            for (long customerId = 1; customerId <= 2; customerId++) {
                accounts.openMissing(customerId, () -> Math.round(Math.random() * 8_000_000) / 100.0);
            }
        };
    }
}
