package badr.toubani.telegrambot.signup;

import badr.toubani.common.security.ServiceTokenProvider;
import badr.toubani.telegrambot.chat.CreditGateway;
import badr.toubani.telegrambot.chat.SignupGateway;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ProblemDetail;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;

import java.time.Duration;
import java.util.HashMap;
import java.util.Map;

/** Appels internes a customer-service, avec le jeton du bot. */
@Component
public class HttpSignupGateway implements SignupGateway {

    private final RestClient http;

    public HttpSignupGateway(@Value("${customer-service-url}") String url, ServiceTokenProvider tokens) {
        var factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(5));
        factory.setReadTimeout(Duration.ofSeconds(10));
        this.http = RestClient.builder().baseUrl(url + "/internal/signup").requestFactory(factory)
                .requestInterceptor((request, body, execution) -> {
                    request.getHeaders().setBearerAuth(tokens.token());
                    return execution.execute(request, body);
                }).build();
    }

    private record Code(String otp) { }

    @Override
    public void open(String token, long telegramUserId) {
        post("/open", Map.of("token", token, "telegramUserId", telegramUserId));
    }

    @Override
    public String shareContact(long telegramUserId, Long contactUserId, String phone) {
        var body = new HashMap<String, Object>(Map.of("telegramUserId", telegramUserId, "phone", phone));
        body.put("contactUserId", contactUserId);
        return post("/contact", body).otp();
    }

    @Override
    public String resend(long telegramUserId) {
        return post("/resend", Map.of("telegramUserId", telegramUserId)).otp();
    }

    private Code post(String path, Object body) {
        try {
            return http.post().uri(path).body(body).retrieve().body(Code.class);
        } catch (HttpClientErrorException e) {
            var problem = e.getStatusCode().value() == 401 || e.getStatusCode().value() == 403
                    ? null : e.getResponseBodyAs(ProblemDetail.class);
            if (problem == null || problem.getDetail() == null) throw e;
            throw new CreditGateway.RejectedException(problem.getDetail());
        }
    }
}
