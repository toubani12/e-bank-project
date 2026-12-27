package badr.toubani.creditservice.web;

import badr.toubani.creditservice.service.Client;
import badr.toubani.creditservice.service.TelegramLinkService;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

/** Association faite a l'inscription. Acces limite au role SERVICE_INTERNE par ResourceServerConfig. */
@RestController
@RequestMapping("/internal/telegram-links")
public class InternalTelegramLinkController {

    private final TelegramLinkService service;

    public InternalTelegramLinkController(TelegramLinkService service) {
        this.service = service;
    }

    public record NewLink(String clientId, String username, String name) { }

    @PutMapping("/{telegramUserId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void link(@PathVariable long telegramUserId, @RequestBody NewLink body) {
        service.link(telegramUserId, new Client(body.clientId(), body.username(), body.name()));
    }
}
