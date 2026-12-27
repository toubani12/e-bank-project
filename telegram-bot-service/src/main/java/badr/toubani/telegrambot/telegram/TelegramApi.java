package badr.toubani.telegrambot.telegram;

import badr.toubani.telegrambot.chat.ChatOutput;
import badr.toubani.telegrambot.chat.SignupDialog;
import com.fasterxml.jackson.annotation.JsonProperty;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.time.Duration;
import java.util.List;
import java.util.Map;

/** Methodes de l'API Bot de Telegram utilisees par le chatbot. */
@Component
public class TelegramApi implements ChatOutput {

    static final int POLL_SECONDS = 25;

    private final RestClient http;

    public TelegramApi(@Value("${telegram.api-url}") String apiUrl, @Value("${telegram.bot-token}") String token) {
        var factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(10));
        factory.setReadTimeout(Duration.ofSeconds(POLL_SECONDS + 10));
        this.http = RestClient.builder().baseUrl(apiUrl + "/bot" + token).requestFactory(factory).build();
    }

    public record Updates(List<Update> result) { }

    public record Update(@JsonProperty("update_id") long id, Message message,
                         @JsonProperty("callback_query") CallbackQuery callbackQuery) { }

    public record Message(User from, Chat chat, String text, Contact contact) { }

    /** user_id est absent si le contact n'a pas de compte Telegram. */
    public record Contact(@JsonProperty("phone_number") String phoneNumber, @JsonProperty("user_id") Long userId) { }

    public record CallbackQuery(String id, User from, String data) { }

    public record User(long id) { }

    public record Chat(long id, String type) { }

    List<Update> updates(long offset) {
        var body = Map.of("offset", offset, "timeout", POLL_SECONDS,
                "allowed_updates", List.of("message", "callback_query"));
        return http.post().uri("/getUpdates").body(body).retrieve().body(Updates.class).result();
    }

    void acknowledge(CallbackQuery query) {
        call("/answerCallbackQuery", Map.of("callback_query_id", query.id()));
    }

    @Override
    public void send(long chatId, String text) {
        call("/sendMessage", Map.of("chat_id", chatId, "text", text));
    }

    @Override
    public void askConfirmation(long chatId, String text, String draftId) {
        call("/sendMessage", Map.of("chat_id", chatId, "text", text, "reply_markup",
                Map.of("inline_keyboard", List.of(List.of(
                        Map.of("text", "Confirmer", "callback_data", "confirm:" + draftId),
                        Map.of("text", "Annuler", "callback_data", "cancel:" + draftId))))));
    }

    @Override
    public void askContact(long chatId, String text) {
        call("/sendMessage", Map.of("chat_id", chatId, "text", text, "reply_markup",
                Map.of("keyboard", List.of(List.of(Map.of("text", "Partager mon numéro", "request_contact", true))),
                        "resize_keyboard", true, "one_time_keyboard", true)));
    }

    @Override
    public void sendCode(long chatId, String text) {
        call("/sendMessage", Map.of("chat_id", chatId, "text", text, "reply_markup",
                Map.of("inline_keyboard", List.of(List.of(
                        Map.of("text", "Renvoyer le code", "callback_data", SignupDialog.RESEND))))));
    }

    private void call(String method, Object body) {
        http.post().uri(method).body(body).retrieve().toBodilessEntity();
    }
}
