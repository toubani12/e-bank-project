package badr.toubani.accountservice;

import badr.toubani.accountservice.enums.AccountType;
import badr.toubani.accountservice.repository.BankAccountRepository;
import badr.toubani.accountservice.service.AccountService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
class AccountServiceTest {

    @Autowired BankAccountRepository accounts;

    @Test
    void openingTwiceKeepsOneAccountPerTypeAndItsBalance() {
        var service = new AccountService(accounts);
        service.openMissing(7, () -> 0);
        assertThat(accounts.findByCustomerId(7L)).hasSize(2).allMatch(a -> a.getBalance() == 0)
                .extracting(a -> a.getType()).containsExactlyInAnyOrder(AccountType.values());

        accounts.findByCustomerId(7L).forEach(a -> a.setBalance(150));
        service.openMissing(7, () -> 0);
        assertThat(accounts.findByCustomerId(7L)).hasSize(2).allMatch(a -> a.getBalance() == 150);
    }
}
