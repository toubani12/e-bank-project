package badr.toubani.creditservice.service;

import badr.toubani.common.events.CreditEvent;
import badr.toubani.creditservice.entities.Channel;
import badr.toubani.creditservice.entities.CreditRequest;
import badr.toubani.creditservice.entities.CreditStatus;
import badr.toubani.creditservice.entities.OutboxEvent;
import badr.toubani.creditservice.repository.CreditRequestRepository;
import badr.toubani.creditservice.repository.OutboxRepository;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.UUID;

/** Regles communes aux deux canaux : Angular (REST) et Telegram (MCP) passent par les memes methodes. */
@Service
@Transactional
public class CreditRequestService {

    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("yyyyMMdd").withZone(ZoneOffset.UTC);

    private final CreditRequestRepository requests;
    private final OutboxRepository outbox;
    private final CreditRules rules;
    private final ObjectMapper json;

    public CreditRequestService(CreditRequestRepository requests, OutboxRepository outbox,
                                CreditRules rules, ObjectMapper json) {
        this.requests = requests;
        this.outbox = outbox;
        this.rules = rules;
        this.json = json;
    }

    public CreditRequest submit(Client client, Channel channel, BigDecimal amount, Integer durationMonths,
                                String confirmationId) {
        if (confirmationId != null) {
            var existing = requests.findByConfirmationId(confirmationId)
                    .filter(r -> r.getClientId().equals(client.id()));
            if (existing.isPresent()) return existing.get();
        }
        rules.check(amount, durationMonths);
        Instant now = Instant.now();
        CreditRequest request = requests.save(CreditRequest.builder()
                .reference(newReference(now))
                .clientId(client.id())
                .clientUsername(client.username())
                .clientName(client.name())
                .channel(channel)
                .amount(amount)
                .durationMonths(durationMonths)
                .status(CreditStatus.EN_ATTENTE)
                .createdAt(now)
                .confirmationId(confirmationId)
                .build());
        record(CreditEvent.Type.CREDIT_REQUEST_CREATED, request, now);
        return request;
    }

    public CreditRequest decide(String reference, boolean accepted, String reason, String advisor) {
        if (reason == null || reason.isBlank() || reason.length() > 500) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "Un motif de 500 caractères maximum est obligatoire");
        }
        CreditRequest request = requests.findForDecision(reference).orElseThrow(CreditRequestService::notFound);
        if (request.getStatus() != CreditStatus.EN_ATTENTE) {
            throw new BusinessException(HttpStatus.CONFLICT, "La demande " + reference + " est déjà traitée");
        }
        Instant now = Instant.now();
        request.setStatus(accepted ? CreditStatus.ACCEPTEE : CreditStatus.REFUSEE);
        request.setReason(reason.strip());
        request.setDecidedBy(advisor);
        request.setDecidedAt(now);
        request.setDecisionDelaySeconds(Duration.between(request.getCreatedAt(), now).toSeconds());
        record(CreditEvent.Type.CREDIT_REQUEST_DECIDED, request, now);
        return request;
    }

    @Transactional(readOnly = true)
    public CreditRequest get(String reference) {
        return requests.findByReference(reference).orElseThrow(CreditRequestService::notFound);
    }

    /** Un client n'accede qu'a ses propres demandes. */
    @Transactional(readOnly = true)
    public CreditRequest getOwned(String reference, String clientId) {
        CreditRequest request = get(reference);
        if (!request.getClientId().equals(clientId)) {
            throw new BusinessException(HttpStatus.FORBIDDEN, "Cette demande appartient à un autre client");
        }
        return request;
    }

    @Transactional(readOnly = true)
    public List<CreditRequest> ownedBy(String clientId) {
        return requests.findByClientIdOrderByCreatedAtDesc(clientId);
    }

    @Transactional(readOnly = true)
    public List<CreditRequest> submittedBetween(Instant from, Instant to) {
        return requests.findByCreatedAtGreaterThanEqualAndCreatedAtLessThanOrderByCreatedAtDesc(from, to);
    }

    @Transactional(readOnly = true)
    public CreditStats stats(Instant from, Instant to) {
        long pending = 0, accepted = 0, refused = 0, delay = 0;
        for (var row : requests.countByStatus(from, to)) {
            switch (row.getStatus()) {
                case EN_ATTENTE -> pending = row.getTotal();
                case ACCEPTEE -> accepted = row.getTotal();
                case REFUSEE -> refused = row.getTotal();
            }
            delay += row.getDelaySeconds();
        }
        long decided = accepted + refused;
        return new CreditStats(pending, accepted, refused, decided == 0 ? null : delay / decided);
    }

    private void record(CreditEvent.Type type, CreditRequest r, Instant now) {
        var event = new CreditEvent(UUID.randomUUID().toString(), type, r.getReference(), r.getClientId(),
                r.getClientUsername(), r.getChannel().name(), r.getAmount(), r.getDurationMonths(),
                r.getStatus().name(), r.getReason(), r.getDecidedBy(), now);
        try {
            outbox.save(new OutboxEvent(r.getReference(), json.writeValueAsString(event)));
        } catch (JsonProcessingException e) {
            throw new IllegalStateException(e);
        }
    }

    private static String newReference(Instant now) {
        return "CR-" + DAY.format(now) + "-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
    }

    private static BusinessException notFound() {
        return new BusinessException(HttpStatus.NOT_FOUND, "Demande introuvable");
    }
}
