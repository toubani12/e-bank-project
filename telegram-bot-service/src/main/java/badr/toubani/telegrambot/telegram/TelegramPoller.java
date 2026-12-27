package badr.toubani.telegrambot.telegram;

import badr.toubani.telegrambot.chat.Conversation;
import badr.toubani.telegrambot.chat.SignupDialog;
import badr.toubani.telegrambot.telegram.TelegramApi.CallbackQuery;
import badr.toubani.telegrambot.telegram.TelegramApi.Message;
import badr.toubani.telegrambot.telegram.TelegramApi.Update;
import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/** Lit les messages par long polling : aucune URL publique n'est necessaire. */
@Component
public class TelegramPoller {

    private static final Logger log = LoggerFactory.getLogger(TelegramPoller.class);

    private final TelegramApi api;
    private final Conversation conversation;
    private final SignupDialog signup;
    private final boolean enabled;
    private volatile boolean running;

    public TelegramPoller(TelegramApi api, Conversation conversation, SignupDialog signup,
                          @Value("${telegram.bot-token}") String token) {
        this.api = api;
        this.conversation = conversation;
        this.signup = signup;
        this.enabled = !token.isBlank();
    }

    @EventListener(ApplicationReadyEvent.class)
    public void start() {
        if (!enabled) {
            log.warn("TELEGRAM_BOT_TOKEN absent : le chatbot est inactif (voir .env.example)");
            return;
        }
        running = true;
        Thread.ofPlatform().daemon().name("telegram-poller").start(this::poll);
    }

    @PreDestroy
    void stop() {
        running = false;
    }

    private void poll() {
        log.info("Chatbot Telegram demarre");
        long offset = 0;
        while (running) {
            try {
                for (Update update : api.updates(offset)) {
                    offset = update.id() + 1;
                    handle(update);
                }
            } catch (RuntimeException e) {
                // le message de l'exception contient l'URL, donc le jeton du bot : ne pas le journaliser
                log.warn("Telegram injoignable ({}), nouvel essai", e.getClass().getSimpleName());
                pause();
            }
        }
    }

    private void handle(Update update) {
        try {
            if (update.callbackQuery() != null) {
                api.acknowledge(update.callbackQuery());
                onButton(update.callbackQuery());
            } else if (update.message() != null && "private".equals(update.message().chat().type())) {
                onMessage(update.message());
            }
        } catch (RuntimeException e) {
            log.error("Message {} non traite ({})", update.id(), e.getClass().getSimpleName());
        }
    }

    private void onButton(CallbackQuery query) {
        if (SignupDialog.RESEND.equals(query.data())) signup.onResend(query.from().id());
        else conversation.onButton(query.from().id(), query.data());
    }

    private void onMessage(Message message) {
        long user = message.from().id();
        if (message.contact() != null) {
            signup.onContact(user, message.contact().userId(), message.contact().phoneNumber());
        } else if (message.text() != null && SignupDialog.isSignupLink(message.text())) {
            signup.onLink(user, message.text());
        } else if (message.text() != null) {
            conversation.onText(user, message.text());
        }
    }

    private void pause() {
        try {
            Thread.sleep(3000);
        } catch (InterruptedException e) {
            running = false;
        }
    }
}
