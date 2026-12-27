package badr.toubani.creditservice.service;

import badr.toubani.creditservice.entities.TelegramLink;
import badr.toubani.creditservice.entities.TelegramLinkCode;
import badr.toubani.creditservice.repository.TelegramLinkCodeRepository;
import badr.toubani.creditservice.repository.TelegramLinkRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;

@Service
@Transactional
public class TelegramLinkService {

    private static final String ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final Duration VALIDITY = Duration.ofMinutes(10);

    private final TelegramLinkRepository links;
    private final TelegramLinkCodeRepository codes;
    private final SecureRandom random = new SecureRandom();

    public TelegramLinkService(TelegramLinkRepository links, TelegramLinkCodeRepository codes) {
        this.links = links;
        this.codes = codes;
    }

    public TelegramLinkCode newCode(Client client) {
        codes.deleteByClientId(client.id());
        StringBuilder code = new StringBuilder();
        for (int i = 0; i < 10; i++) code.append(ALPHABET.charAt(random.nextInt(ALPHABET.length())));
        return codes.save(new TelegramLinkCode(code.toString(), client.id(), client.username(), client.name(),
                Instant.now().plus(VALIDITY)));
    }

    public Client link(long telegramUserId, String code) {
        TelegramLinkCode found = codes.findById(code == null ? "" : code.strip().toUpperCase())
                .filter(c -> c.getExpiresAt().isAfter(Instant.now()))
                .orElseThrow(TelegramLinkService::invalidCode);
        if (codes.consume(found.getCode()) == 0) throw invalidCode();
        Client client = new Client(found.getClientId(), found.getClientUsername(), found.getClientName());
        link(telegramUserId, client);
        return client;
    }

    /** Association d'un client deja identifie : un compte Telegram par client, le dernier remplace le precedent. */
    public void link(long telegramUserId, Client client) {
        links.deleteByClientId(client.id());
        links.save(new TelegramLink(telegramUserId, client.id(), client.username(), client.name(), Instant.now()));
    }

    public void unlink(String clientId) {
        links.deleteByClientId(clientId);
    }

    @Transactional(readOnly = true)
    public Optional<TelegramLink> linkOf(String clientId) {
        return links.findByClientId(clientId);
    }

    @Transactional(readOnly = true)
    public Client clientOf(long telegramUserId) {
        return links.findById(telegramUserId)
                .map(l -> new Client(l.getClientId(), l.getClientUsername(), l.getClientName()))
                .orElseThrow(() -> new BusinessException(HttpStatus.FORBIDDEN,
                        "Ce compte Telegram n'est pas associé à un client E-Bank"));
    }

    private static BusinessException invalidCode() {
        return new BusinessException(HttpStatus.BAD_REQUEST, "Code d'association invalide ou expiré");
    }
}
