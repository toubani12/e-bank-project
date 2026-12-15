package badr.toubani.creditservice.web;

import badr.toubani.creditservice.entities.Channel;
import badr.toubani.creditservice.entities.CreditRequest;
import badr.toubani.creditservice.service.Client;
import badr.toubani.creditservice.service.CreditRequestService;
import badr.toubani.creditservice.service.CreditStats;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

@RestController
@RequestMapping("/credit-requests")
public class CreditRequestController {

    private static final String MIN = "1970-01-01T00:00:00Z";
    private static final String MAX = "9999-12-31T00:00:00Z";

    private final CreditRequestService service;

    public CreditRequestController(CreditRequestService service) {
        this.service = service;
    }

    public record NewRequest(BigDecimal amount, Integer durationMonths) { }

    public record Decision(boolean accepted, String reason) { }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('CLIENT')")
    public CreditRequest submit(@RequestBody NewRequest body, @AuthenticationPrincipal Jwt jwt) {
        return service.submit(Client.from(jwt), Channel.ANGULAR, body.amount(), body.durationMonths(), null);
    }

    @GetMapping("/mine")
    @PreAuthorize("hasRole('CLIENT')")
    public List<CreditRequest> mine(@AuthenticationPrincipal Jwt jwt) {
        return service.ownedBy(jwt.getSubject());
    }

    @GetMapping("/{reference}")
    @PreAuthorize("hasAnyRole('CLIENT', 'CONSEILLER')")
    public CreditRequest get(@PathVariable String reference, Authentication auth, @AuthenticationPrincipal Jwt jwt) {
        boolean advisor = auth.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ROLE_CONSEILLER"));
        return advisor ? service.get(reference) : service.getOwned(reference, jwt.getSubject());
    }

    /** from inclus, to exclu : filtre sur la date de depot. */
    @GetMapping
    @PreAuthorize("hasRole('CONSEILLER')")
    public List<CreditRequest> all(@RequestParam(defaultValue = MIN) Instant from,
                                   @RequestParam(defaultValue = MAX) Instant to) {
        return service.submittedBetween(from, to);
    }

    @GetMapping("/stats")
    @PreAuthorize("hasRole('CONSEILLER')")
    public CreditStats stats(@RequestParam(defaultValue = MIN) Instant from,
                             @RequestParam(defaultValue = MAX) Instant to) {
        return service.stats(from, to);
    }

    @PutMapping("/{reference}/decision")
    @PreAuthorize("hasRole('CONSEILLER')")
    public CreditRequest decide(@PathVariable String reference, @RequestBody Decision body, Authentication auth) {
        return service.decide(reference, body.accepted(), body.reason(), auth.getName());
    }
}
