package badr.toubani.accountservice.web;

import badr.toubani.accountservice.clients.CustomerRestClient;
import badr.toubani.accountservice.entities.BankAccount;
import badr.toubani.accountservice.model.Customer;
import badr.toubani.accountservice.repository.BankAccountRepository;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@RestController
public class AccountRestController {
    private final BankAccountRepository accountRepository;
    private final CustomerRestClient customerRestClient;

    public AccountRestController(BankAccountRepository accountRepository, CustomerRestClient customerRestClient) {
        this.accountRepository = accountRepository;
        this.customerRestClient = customerRestClient;
    }

    @GetMapping("/accounts")
    @PreAuthorize("hasRole('CONSEILLER')")
    public List<BankAccount> accountList() {
        List<BankAccount> accounts = accountRepository.findAll();
        accounts.forEach(a -> a.setCustomer(customerRestClient.findCustomerById(a.getCustomerId())));
        return accounts;
    }

    @GetMapping("/accounts/me")
    @PreAuthorize("hasRole('CLIENT')")
    public List<BankAccount> myAccounts() {
        Customer me;
        try {
            me = customerRestClient.currentCustomer();
        } catch (Exception e) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Service clients indisponible", e);
        }
        return accountRepository.findByCustomerId(me.getId());
    }

    @GetMapping("/accounts/{id}")
    @PreAuthorize("hasRole('CONSEILLER')")
    public BankAccount bankAccountById(@PathVariable String id) {
        BankAccount account = accountRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Compte introuvable"));
        account.setCustomer(customerRestClient.findCustomerById(account.getCustomerId()));
        return account;
    }
}
