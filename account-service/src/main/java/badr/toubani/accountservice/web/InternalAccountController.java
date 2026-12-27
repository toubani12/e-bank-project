package badr.toubani.accountservice.web;

import badr.toubani.accountservice.service.AccountService;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

/** Ouverture des comptes a l'inscription. Acces limite au role SERVICE_INTERNE par ResourceServerConfig. */
@RestController
@RequestMapping("/internal/accounts")
public class InternalAccountController {

    private final AccountService accounts;

    public InternalAccountController(AccountService accounts) {
        this.accounts = accounts;
    }

    @PutMapping("/{customerId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void open(@PathVariable long customerId) {
        accounts.openMissing(customerId, () -> 0);
    }
}
