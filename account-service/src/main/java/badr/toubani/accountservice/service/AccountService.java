package badr.toubani.accountservice.service;

import badr.toubani.accountservice.entities.BankAccount;
import badr.toubani.accountservice.enums.AccountType;
import badr.toubani.accountservice.repository.BankAccountRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.UUID;
import java.util.function.DoubleSupplier;

@Service
public class AccountService {

    private final BankAccountRepository accounts;

    public AccountService(BankAccountRepository accounts) {
        this.accounts = accounts;
    }

    /** Un compte par type. L'identifiant depend du client et du type : un nouvel appel ne cree ni ne modifie rien. */
    @Transactional
    public void openMissing(long customerId, DoubleSupplier balance) {
        for (AccountType type : AccountType.values()) {
            String id = UUID.nameUUIDFromBytes((customerId + ":" + type).getBytes(StandardCharsets.UTF_8)).toString();
            if (accounts.existsById(id)) continue;
            accounts.save(BankAccount.builder()
                    .accountId(id)
                    .currency("MAD")
                    .balance(balance.getAsDouble())
                    .createAt(LocalDate.now())
                    .type(type)
                    .customerId(customerId)
                    .build());
        }
    }
}
