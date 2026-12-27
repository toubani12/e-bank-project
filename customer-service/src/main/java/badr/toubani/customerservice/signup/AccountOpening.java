package badr.toubani.customerservice.signup;

import badr.toubani.customerservice.entities.Customer;
import badr.toubani.customerservice.entities.Signup;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClientException;

/**
 * Cree le compte du client une fois son numero verifie. Aucune transaction ne couvre l'ensemble : chaque etape
 * peut etre rejouee, et le compte Keycloak n'est active qu'a la fin.
 */
@Service
public class AccountOpening {

    private static final Logger log = LoggerFactory.getLogger(AccountOpening.class);

    private final SignupService signups;
    private final KeycloakUsers users;
    private final BankingServices banking;

    public AccountOpening(SignupService signups, KeycloakUsers users, BankingServices banking) {
        this.signups = signups;
        this.users = users;
        this.banking = banking;
    }

    public void complete(String signupId, String password) {
        if (password == null || password.length() < 10 || password.length() > 128) {
            throw new SignupException(HttpStatus.BAD_REQUEST, "Le mot de passe doit contenir de 10 à 128 caractères");
        }
        Signup signup = signups.verified(signupId);
        try {
            open(signup, password);
        } catch (RestClientException | DataAccessException e) {
            // pas de message d'exception dans le journal : il peut contenir le numero
            log.error("Creation de compte interrompue ({})", e.getClass().getSimpleName());
            throw new SignupException(HttpStatus.SERVICE_UNAVAILABLE,
                    "La création du compte n'a pas abouti. Réessayez dans un instant");
        }
    }

    private void open(Signup signup, String password) {
        var user = users.findOrCreate(signup);
        if (user.enabled()) {
            // tout etait fait sauf la derniere ecriture locale : le mot de passe choisi alors reste le bon
            signups.finish(signup);
            throw SignupService.alreadyOpened();
        }
        users.setPassword(user.id(), password);
        users.grantClientRole(user.id());
        Customer customer = signups.saveCustomer(signup);
        banking.openAccounts(customer.getId());
        banking.linkTelegram(signup.getTelegramUserId(), user.id(), signup.getPhone(),
                signup.getFirstName() + " " + signup.getLastName());
        users.enable(user.id());
        signups.finish(signup);
        log.info("Compte ouvert pour le client {}", customer.getId());
    }
}
