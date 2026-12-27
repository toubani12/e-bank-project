package badr.toubani.creditservice.service;

import badr.toubani.creditservice.entities.OutboxEvent;
import badr.toubani.creditservice.repository.OutboxRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.concurrent.TimeUnit;

/**
 * Publie les evenements deja enregistres en base. Si Kafka est arrete, ils restent dans la table et partent
 * a son retour. Un evenement peut donc etre envoye deux fois : les consommateurs filtrent sur eventId.
 */
@Component
public class OutboxPublisher {

    private static final Logger log = LoggerFactory.getLogger(OutboxPublisher.class);

    private final OutboxRepository outbox;
    private final KafkaTemplate<String, String> kafka;
    private final String topic;

    public OutboxPublisher(OutboxRepository outbox, KafkaTemplate<String, String> kafka,
                           @Value("${credit.topic}") String topic) {
        this.outbox = outbox;
        this.kafka = kafka;
        this.topic = topic;
    }

    @Scheduled(fixedDelay = 1000)
    public void publishPending() throws InterruptedException {
        for (OutboxEvent event : outbox.findTop50ByPublishedAtIsNullOrderById()) {
            try {
                kafka.send(topic, event.getReference(), event.getPayload()).get(10, TimeUnit.SECONDS);
            } catch (InterruptedException e) {
                throw e;
            } catch (Exception e) {
                log.warn("Kafka indisponible, nouvel essai plus tard : {}", e.getMessage());
                return;
            }
            event.setPublishedAt(Instant.now());
            outbox.save(event);
            log.info("Evenement publie sur {} (cle {})", topic, event.getReference());
        }
    }
}
