package badr.toubani.accountservice;

import badr.toubani.accountservice.entities.BankAccount;
import badr.toubani.accountservice.enums.AccountType;
import badr.toubani.accountservice.repository.BankAccountRepository;
import badr.toubani.common.security.ResourceServerConfig;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;

import java.time.LocalDate;
import java.util.UUID;

@SpringBootApplication
@EnableFeignClients
@Import(ResourceServerConfig.class)
public class AccountServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(AccountServiceApplication.class, args);
    }

    /** Un compte courant et un compte epargne pour les deux clients de demonstration (ids 1 et 2). */
    @Bean
    CommandLineRunner commandLineRunner(BankAccountRepository accountRepository) {
        return args -> {
            for (long customerId = 1; customerId <= 2; customerId++) {
                for (AccountType type : AccountType.values()) {
                    accountRepository.save(BankAccount.builder()
                            .accountId(UUID.randomUUID().toString())
                            .currency("MAD")
                            .balance(Math.round(Math.random() * 8_000_000) / 100.0)
                            .createAt(LocalDate.now())
                            .type(type)
                            .customerId(customerId)
                            .build());
                }
            }
        };
    }
}
