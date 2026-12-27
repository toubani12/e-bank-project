package badr.toubani.notificationservice;

import badr.toubani.common.events.CreditEvent;
import badr.toubani.notificationservice.kafka.DecisionConsumer;
import badr.toubani.notificationservice.repository.NotificationRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;

import java.math.BigDecimal;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
class DecisionConsumerTest {

    @Autowired NotificationRepository notifications;
    private final ObjectMapper json = new ObjectMapper().findAndRegisterModules();

    @Test
    void replayedDecisionCreatesOneNotificationAndCreationIsIgnored() throws Exception {
        var consumer = new DecisionConsumer(notifications, json);
        String decided = event("e-1", CreditEvent.Type.CREDIT_REQUEST_DECIDED);

        consumer.onEvent(event("e-0", CreditEvent.Type.CREDIT_REQUEST_CREATED));
        consumer.onEvent(decided);
        consumer.onEvent(decided);

        assertThat(notifications.findByClientIdOrderByCreatedAtDesc("sub-1")).singleElement()
                .satisfies(n -> assertThat(n.getMessage()).contains("CR-1", "acceptée", "Dossier solide"));
    }

    private String event(String id, CreditEvent.Type type) throws Exception {
        return json.writeValueAsString(new CreditEvent(id, type, "CR-1", "sub-1", "client1", "TELEGRAM",
                new BigDecimal("50000"), 24, "ACCEPTEE", "Dossier solide", "conseiller1", Instant.now()));
    }
}
