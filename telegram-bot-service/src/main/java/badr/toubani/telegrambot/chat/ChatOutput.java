package badr.toubani.telegrambot.chat;

public interface ChatOutput {

    void send(long chatId, String text);

    /** Message suivi des boutons Confirmer et Annuler. */
    void askConfirmation(long chatId, String text, String draftId);

    /** Message suivi du bouton Partager mon numero, propose par Telegram. */
    void askContact(long chatId, String text);

    /** Message suivi du bouton Renvoyer le code. */
    void sendCode(long chatId, String text);
}
