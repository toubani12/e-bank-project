package badr.toubani.common.events;

import java.math.BigDecimal;
import java.time.Instant;

/** Evenement publie sur le topic credit-events, avec la reference de la demande comme cle. */
public record CreditEvent(
        String eventId,
        Type type,
        String reference,
        String clientId,
        String clientUsername,
        String channel,
        BigDecimal amount,
        int durationMonths,
        String status,
        String reason,
        String decidedBy,
        Instant occurredAt) {

    public enum Type { CREDIT_REQUEST_CREATED, CREDIT_REQUEST_DECIDED }
}
