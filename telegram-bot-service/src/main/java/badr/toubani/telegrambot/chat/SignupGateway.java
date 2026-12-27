package badr.toubani.telegrambot.chat;

/** Operations de customer-service utilisees pendant l'inscription. Un refus leve CreditGateway.RejectedException. */
public interface SignupGateway {

    void open(String token, long telegramUserId);

    /** @return le code a transmettre au client */
    String shareContact(long telegramUserId, Long contactUserId, String phone);

    String resend(long telegramUserId);
}
