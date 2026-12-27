package badr.toubani.customerservice.signup;

import badr.toubani.common.security.ServiceTokenProvider;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.Map;

/** Appels internes a account-service et credit-service. Les deux operations peuvent etre repetees sans doublon. */
@Component
public class BankingServices {

    private final RestClient accounts;
    private final RestClient credit;

    public BankingServices(SignupProperties properties, ServiceTokenProvider tokens) {
        this.accounts = ServiceClients.create(properties.accountServiceUrl(), tokens);
        this.credit = ServiceClients.create(properties.creditServiceUrl(), tokens);
    }

    public void openAccounts(long customerId) {
        accounts.put().uri("/internal/accounts/{customerId}", customerId).retrieve().toBodilessEntity();
    }

    public void linkTelegram(long telegramUserId, String clientId, String username, String name) {
        credit.put().uri("/internal/telegram-links/{id}", telegramUserId)
                .body(Map.of("clientId", clientId, "username", username, "name", name)).retrieve().toBodilessEntity();
    }
}
