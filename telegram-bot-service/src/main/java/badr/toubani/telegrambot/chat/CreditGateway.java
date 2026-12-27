package badr.toubani.telegrambot.chat;

import java.math.BigDecimal;

/** Operations de credit-service utilisees par la conversation (implementees par des appels MCP). */
public interface CreditGateway {

    String link(long telegramUserId, String code);

    String customerName(long telegramUserId);

    String submit(long telegramUserId, BigDecimal amount, int durationMonths, String confirmationId);

    /** Refus metier : le message est destine au client. */
    class RejectedException extends RuntimeException {
        public RejectedException(String message) {
            super(message);
        }
    }
}
