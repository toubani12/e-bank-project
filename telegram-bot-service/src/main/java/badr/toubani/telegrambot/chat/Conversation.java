package badr.toubani.telegrambot.chat;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Dialogue de demande de credit : montant, duree, recapitulatif, confirmation.
 * Le brouillon reste en memoire ; l'outil MCP de depot n'est appele qu'apres la confirmation.
 */
@Component
public class Conversation {

    private static final Logger log = LoggerFactory.getLogger(Conversation.class);
    private static final Duration VALIDITY = Duration.ofMinutes(15);
    private static final String UNAVAILABLE = "Le service de crédit est momentanément indisponible. ";
    private static final String HELP = """
            Commandes :
            /credit : demander un crédit
            /annuler : abandonner la demande en cours""";

    private record Draft(String id, BigDecimal amount, Integer duration, Instant startedAt) {
        boolean complete() {
            return amount != null && duration != null;
        }
    }

    private final Map<Long, Draft> drafts = new ConcurrentHashMap<>();
    private final CreditGateway credit;
    private final ChatOutput out;
    private final CreditLimits limits;

    public Conversation(CreditGateway credit, ChatOutput out, CreditLimits limits) {
        this.credit = credit;
        this.out = out;
        this.limits = limits;
    }

    public void onText(long user, String message) {
        String text = message.strip();
        String[] words = text.split("\\s+", 2);
        switch (words[0].toLowerCase()) {
            case "/start" -> start(user, words.length > 1 ? words[1] : null);
            case "/credit" -> begin(user);
            case "/annuler" -> cancel(user);
            default -> answer(user, text);
        }
    }

    public void onButton(long user, String data) {
        Draft draft = current(user);
        String[] parts = data.split(":", 2);
        if (draft == null || !draft.complete() || parts.length != 2 || !draft.id().equals(parts[1])) {
            out.send(user, "Ce récapitulatif n'est plus valable. Tapez /credit pour recommencer.");
        } else if (parts[0].equals("confirm")) {
            submit(user, draft);
        } else {
            cancel(user);
        }
    }

    private void start(long user, String code) {
        if (code == null) {
            out.send(user, "Bienvenue chez E-Bank. Pour associer votre compte, ouvrez l'onglet Telegram de votre "
                    + "espace client et envoyez ici la commande affichée.\n\n" + HELP);
            return;
        }
        call(user, "", () -> out.send(user, "Compte associé. Bonjour " + credit.link(user, code) + ".\n\n" + HELP));
    }

    private void begin(long user) {
        call(user, "", () -> {
            String name = credit.customerName(user);
            drafts.put(user, new Draft(UUID.randomUUID().toString(), null, null, Instant.now()));
            out.send(user, "%s, quel montant souhaitez-vous emprunter (de %s à %s DH) ?"
                    .formatted(name, limits.minAmount(), limits.maxAmount()));
        });
    }

    private void answer(long user, String text) {
        Draft draft = current(user);
        if (draft == null) {
            out.send(user, HELP);
        } else if (draft.amount() == null) {
            readAmount(user, draft, text);
        } else if (draft.duration() == null) {
            readDuration(user, draft, text);
        } else {
            out.send(user, "Utilisez les boutons Confirmer ou Annuler du récapitulatif.");
        }
    }

    private void readAmount(long user, Draft draft, String text) {
        BigDecimal amount = null;
        try {
            amount = new BigDecimal(text.toLowerCase().replaceAll("dh|mad|\\s|\\h", "").replace(',', '.'));
        } catch (NumberFormatException ignored) {
            // traite comme un montant invalide
        }
        if (amount == null || amount.compareTo(limits.minAmount()) < 0 || amount.compareTo(limits.maxAmount()) > 0
                || amount.stripTrailingZeros().scale() > 2) {
            out.send(user, "Montant non valable. Indiquez un nombre entre %s et %s, par exemple 50000."
                    .formatted(limits.minAmount(), limits.maxAmount()));
            return;
        }
        drafts.put(user, new Draft(draft.id(), amount, null, draft.startedAt()));
        out.send(user, "Sur combien de mois (de %d à %d) ?".formatted(limits.minDuration(), limits.maxDuration()));
    }

    private void readDuration(long user, Draft draft, String text) {
        String digits = text.toLowerCase().replaceAll("mois|\\s", "");
        int duration = digits.matches("\\d{1,3}") ? Integer.parseInt(digits) : -1;
        if (duration < limits.minDuration() || duration > limits.maxDuration()) {
            out.send(user, "Durée non valable. Indiquez un nombre de mois entre %d et %d."
                    .formatted(limits.minDuration(), limits.maxDuration()));
            return;
        }
        Draft complete = new Draft(draft.id(), draft.amount(), duration, draft.startedAt());
        drafts.put(user, complete);
        out.askConfirmation(user, "Récapitulatif\nMontant : %s DH\nDurée : %d mois\n\nConfirmez-vous cette demande ?"
                .formatted(complete.amount().toPlainString(), duration), complete.id());
    }

    private void submit(long user, Draft draft) {
        // retire avant l'appel : un double clic n'envoie qu'une demande
        if (!drafts.remove(user, draft)) return;
        boolean sent = call(user, "Votre demande n'est pas confirmée : appuyez de nouveau sur Confirmer dans un instant.",
                () -> out.send(user, "Demande enregistrée. Référence : %s\nStatut : En attente"
                        .formatted(credit.submit(user, draft.amount(), draft.duration(), draft.id()))));
        // meme identifiant de confirmation au prochain essai, donc pas de doublon
        if (!sent) drafts.putIfAbsent(user, draft);
    }

    private void cancel(long user) {
        out.send(user, drafts.remove(user) == null ? "Aucune demande en cours." : "Demande abandonnée, rien n'a été enregistré.");
    }

    private Draft current(long user) {
        Draft draft = drafts.get(user);
        if (draft != null && draft.startedAt().plus(VALIDITY).isBefore(Instant.now())) {
            drafts.remove(user, draft);
            return null;
        }
        return draft;
    }

    /** @return false si credit-service n'a pas repondu */
    private boolean call(long user, String advice, Runnable action) {
        try {
            action.run();
        } catch (CreditGateway.RejectedException e) {
            out.send(user, e.getMessage());
        } catch (RuntimeException e) {
            // le message peut contenir l'URL de Telegram, donc le jeton du bot
            log.error("Appel MCP impossible ({})", e.getClass().getSimpleName());
            out.send(user, (UNAVAILABLE + advice).strip());
            return false;
        }
        return true;
    }
}
