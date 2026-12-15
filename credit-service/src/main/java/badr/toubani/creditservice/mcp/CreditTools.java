package badr.toubani.creditservice.mcp;

import badr.toubani.creditservice.entities.Channel;
import badr.toubani.creditservice.service.CreditRequestService;
import badr.toubani.creditservice.service.TelegramLinkService;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

/**
 * Outils MCP appeles par le chatbot. Le bot transmet l'identifiant Telegram de l'expediteur ;
 * l'identite du client est toujours retrouvee ici, a partir de l'association faite depuis Angular.
 */
@Component
public class CreditTools {

    private final CreditRequestService requests;
    private final TelegramLinkService links;

    public CreditTools(CreditRequestService requests, TelegramLinkService links) {
        this.requests = requests;
        this.links = links;
    }

    public record LinkedCustomer(String name) { }

    public record SubmittedRequest(String reference, String status) { }

    @Tool(name = "linkTelegramAccount",
            description = "Associe un compte Telegram au client E-Bank qui a genere le code depuis Angular.")
    public LinkedCustomer linkTelegramAccount(
            @ToolParam(description = "Identifiant de l'utilisateur Telegram") long telegramUserId,
            @ToolParam(description = "Code a usage unique affiche dans Angular") String code) {
        return new LinkedCustomer(links.link(telegramUserId, code).name());
    }

    @Tool(name = "getLinkedCustomer", description = "Retourne le client E-Bank associe au compte Telegram.")
    public LinkedCustomer getLinkedCustomer(
            @ToolParam(description = "Identifiant de l'utilisateur Telegram") long telegramUserId) {
        return new LinkedCustomer(links.clientOf(telegramUserId).name());
    }

    @Tool(name = "submitCreditRequest",
            description = "Depose une demande de credit deja confirmee par le client et retourne sa reference.")
    public SubmittedRequest submitCreditRequest(
            @ToolParam(description = "Identifiant de l'utilisateur Telegram") long telegramUserId,
            @ToolParam(description = "Montant en DH") BigDecimal amount,
            @ToolParam(description = "Duree en mois") int durationMonths,
            @ToolParam(description = "Identifiant unique de la confirmation") String confirmationId) {
        var request = requests.submit(links.clientOf(telegramUserId), Channel.TELEGRAM, amount, durationMonths,
                confirmationId);
        return new SubmittedRequest(request.getReference(), request.getStatus().name());
    }
}
