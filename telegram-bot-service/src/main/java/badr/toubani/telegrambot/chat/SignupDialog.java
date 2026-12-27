package badr.toubani.telegrambot.chat;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.function.Supplier;

/** Inscription : ouverture du lien, partage du numero, envoi du code. L'etat est garde par customer-service. */
@Component
public class SignupDialog {

    public static final String RESEND = "signup:resend";

    private static final Logger log = LoggerFactory.getLogger(SignupDialog.class);
    private static final String LINK = "/start signup_";

    private final SignupGateway signup;
    private final ChatOutput out;

    public SignupDialog(SignupGateway signup, ChatOutput out) {
        this.signup = signup;
        this.out = out;
    }

    public static boolean isSignupLink(String text) {
        return text.startsWith(LINK);
    }

    public void onLink(long user, String text) {
        call(user, () -> {
            signup.open(text.substring(LINK.length()).strip(), user);
            out.askContact(user, "Bienvenue chez E-Bank. Pour vérifier que le numéro saisi est bien le vôtre, "
                    + "appuyez sur « Partager mon numéro » en bas de l'écran.");
            return null;
        });
    }

    public void onContact(long user, Long contactUserId, String phone) {
        sendCode(user, () -> signup.shareContact(user, contactUserId, phone));
    }

    public void onResend(long user) {
        sendCode(user, () -> signup.resend(user));
    }

    private void sendCode(long user, Supplier<String> request) {
        String code = call(user, request);
        if (code == null) return;
        out.sendCode(user, "Votre code E-Bank : " + code + "\n\nIl est valable 5 minutes. Saisissez-le uniquement sur la "
                + "page d'inscription que vous avez ouverte vous-même et ne le communiquez à personne.");
    }

    private <T> T call(long user, Supplier<T> action) {
        try {
            return action.get();
        } catch (CreditGateway.RejectedException e) {
            out.send(user, e.getMessage());
        } catch (RuntimeException e) {
            log.error("Inscription impossible ({})", e.getClass().getSimpleName());
            out.send(user, "L'inscription est momentanément indisponible. Réessayez dans un instant.");
        }
        return null;
    }
}
