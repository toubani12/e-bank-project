package badr.toubani.creditservice;

import badr.toubani.common.events.CreditEvent;
import badr.toubani.creditservice.entities.Channel;
import badr.toubani.creditservice.entities.CreditStatus;
import badr.toubani.creditservice.repository.*;
import badr.toubani.creditservice.service.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DataJpaTest
class CreditRequestServiceTest {

    private static final Client BADR = new Client("sub-1", "client1", "Badr Eddine Toubani");
    private static final Client MOHAMED = new Client("sub-2", "client2", "Mohamed Elyoussefi");
    private static final Instant MIN = Instant.EPOCH;
    private static final Instant MAX = Instant.parse("9999-12-31T00:00:00Z");

    @Autowired CreditRequestRepository requests;
    @Autowired OutboxRepository outbox;
    @Autowired TelegramLinkRepository links;
    @Autowired TelegramLinkCodeRepository codes;
    @Autowired TestEntityManager em;

    private final ObjectMapper json = new ObjectMapper().findAndRegisterModules();
    private CreditRequestService service;
    private TelegramLinkService linkService;

    @BeforeEach
    void setUp() {
        var rules = new CreditRules(new BigDecimal("1000"), new BigDecimal("500000"), 6, 84);
        service = new CreditRequestService(requests, outbox, rules, json);
        linkService = new TelegramLinkService(links, codes);
    }

    @Test
    void submitsPendingRequestAndRecordsEvent() throws Exception {
        var request = submit(BADR, "50000", 24, null);

        assertThat(request.getReference()).startsWith("CR-");
        assertThat(request.getStatus()).isEqualTo(CreditStatus.EN_ATTENTE);
        var event = json.readValue(outbox.findAll().getFirst().getPayload(), CreditEvent.class);
        assertThat(event.type()).isEqualTo(CreditEvent.Type.CREDIT_REQUEST_CREATED);
        assertThat(event.reference()).isEqualTo(request.getReference());
    }

    @Test
    void sameConfirmationCreatesOneRequest() {
        var first = submit(BADR, "50000", 24, "c-1");
        var second = submit(BADR, "50000", 24, "c-1");

        assertThat(second.getReference()).isEqualTo(first.getReference());
        assertThat(requests.count()).isEqualTo(1);
        assertThat(outbox.count()).isEqualTo(1);
    }

    @Test
    void rejectsInvalidAmountAndDuration() {
        assertThatThrownBy(() -> submit(BADR, "999", 24, null)).hasMessageContaining("montant");
        assertThatThrownBy(() -> submit(BADR, "50000", 5, null)).hasMessageContaining("durée");
        assertThat(requests.count()).isZero();
    }

    @Test
    void decisionIsFinalAndNeedsAReason() {
        var ref = submit(BADR, "50000", 24, null).getReference();

        assertThatThrownBy(() -> service.decide(ref, true, " ", "conseiller1")).hasMessageContaining("motif");
        service.decide(ref, false, "Endettement trop eleve", "conseiller1");
        assertThatThrownBy(() -> service.decide(ref, true, "Erreur", "conseiller1")).hasMessageContaining("déjà traitée");
        assertThat(service.get(ref).getStatus()).isEqualTo(CreditStatus.REFUSEE);
        assertThat(service.get(ref).getReason()).isEqualTo("Endettement trop eleve");
    }

    @Test
    void clientCannotReadAnotherClientRequest() {
        var ref = submit(BADR, "50000", 24, null).getReference();

        assertThat(service.getOwned(ref, BADR.id()).getReference()).isEqualTo(ref);
        assertThatThrownBy(() -> service.getOwned(ref, MOHAMED.id())).hasMessageContaining("autre client");
    }

    @Test
    void statsAverageTheDelayOfDecidedRequestsInThePeriod() {
        var a = submit(BADR, "50000", 24, null);
        var b = submit(BADR, "20000", 12, "c-2");
        submit(MOHAMED, "10000", 12, null);
        var old = submit(MOHAMED, "10000", 12, null);
        Instant now = Instant.now();
        a.setCreatedAt(now.minusSeconds(100));
        b.setCreatedAt(now.minusSeconds(300));
        old.setCreatedAt(now.minus(40, ChronoUnit.DAYS));
        service.decide(a.getReference(), true, "ok", "conseiller1");
        service.decide(b.getReference(), false, "non", "conseiller1");
        em.flush();

        var stats = service.stats(now.minus(1, ChronoUnit.DAYS), MAX);
        assertThat(stats.pending()).isEqualTo(1);
        assertThat(stats.accepted()).isEqualTo(1);
        assertThat(stats.refused()).isEqualTo(1);
        assertThat(stats.averageDecisionSeconds()).isBetween(200L, 202L);
        assertThat(service.stats(MIN, MAX).pending()).isEqualTo(2);
    }

    @Test
    void linkCodeWorksOnceAndIdentifiesTheClient() {
        String code = linkService.newCode(BADR).getCode();

        assertThat(linkService.link(42L, code)).isEqualTo(BADR);
        assertThat(linkService.clientOf(42L)).isEqualTo(BADR);
        em.clear();
        assertThatThrownBy(() -> linkService.link(43L, code)).hasMessageContaining("invalide");
        assertThatThrownBy(() -> linkService.clientOf(43L)).hasMessageContaining("pas associé");
    }

    @Test
    void signupLinkCanBeRepeatedAndMovesToTheNewTelegramAccount() {
        linkService.link(42L, BADR);
        em.clear();
        linkService.link(42L, BADR);
        assertThat(linkService.clientOf(42L)).isEqualTo(BADR);
        em.flush();
        em.clear();
        linkService.link(44L, BADR);
        em.flush();
        assertThat(links.count()).isEqualTo(1);
        assertThat(linkService.clientOf(44L)).isEqualTo(BADR);
    }

    private badr.toubani.creditservice.entities.CreditRequest submit(Client c, String amount, int months, String id) {
        return service.submit(c, Channel.ANGULAR, new BigDecimal(amount), months, id);
    }
}
