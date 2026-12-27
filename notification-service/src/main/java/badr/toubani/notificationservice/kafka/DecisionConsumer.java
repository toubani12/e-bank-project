package badr.toubani.notificationservice.kafka;

import badr.toubani.common.events.CreditEvent;
import badr.toubani.notificationservice.entities.Notification;
import badr.toubani.notificationservice.repository.NotificationRepository;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Component
public class DecisionConsumer {

    private static final Logger log = LoggerFactory.getLogger(DecisionConsumer.class);

    private final NotificationRepository notifications;
    private final ObjectMapper json;

    public DecisionConsumer(NotificationRepository notifications, ObjectMapper json) {
        this.notifications = notifications;
        this.json = json;
    }

    @KafkaListener(topics = "${credit.topic}")
    public void onEvent(String payload) throws JsonProcessingException {
        CreditEvent event = json.readValue(payload, CreditEvent.class);
        if (event.type() != CreditEvent.Type.CREDIT_REQUEST_DECIDED) return;
        if (notifications.existsById(event.eventId())) {
            log.info("Evenement {} deja traite, ignore", event.eventId());
            return;
        }
        String decision = "ACCEPTEE".equals(event.status()) ? "acceptée" : "refusée";
        notifications.save(new Notification(event.eventId(), event.clientId(), event.reference(),
                "Votre demande %s a été %s. Motif : %s".formatted(event.reference(), decision, event.reason()),
                event.occurredAt()));
        log.info("Notification creee pour la demande {}", event.reference());
    }
}
