package badr.toubani.telegrambot.chat;

public interface ChatOutput {

    void send(long chatId, String text);

    /** Message suivi des boutons Confirmer et Annuler. */
    void askConfirmation(long chatId, String text, String draftId);
}
