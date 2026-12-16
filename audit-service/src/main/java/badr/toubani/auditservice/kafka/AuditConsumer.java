package badr.toubani.auditservice.kafka;

import badr.toubani.auditservice.entities.AuditEntry;
import badr.toubani.auditservice.repository.AuditEntryRepository;
import badr.toubani.common.events.CreditEvent;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

import java.time.Instant;

/** Groupe Kafka audit-service : lit le topic independamment des notifications. */
@Component
public class AuditConsumer {

    private final AuditEntryRepository entries;
    private final ObjectMapper json;

    public AuditConsumer(AuditEntryRepository entries, ObjectMapper json) {
        this.entries = entries;
        this.json = json;
    }

    @KafkaListener(topics = "${credit.topic}")
    public void onEvent(String payload) throws JsonProcessingException {
        CreditEvent e = json.readValue(payload, CreditEvent.class);
        if (entries.existsById(e.eventId())) return;
        String actor = e.type() == CreditEvent.Type.CREDIT_REQUEST_DECIDED ? e.decidedBy() : e.clientUsername();
        entries.save(new AuditEntry(e.eventId(), e.type().name(), e.reference(), e.channel(), actor, e.amount(),
                e.durationMonths(), e.status(), e.reason(), e.occurredAt(), Instant.now()));
    }
}
