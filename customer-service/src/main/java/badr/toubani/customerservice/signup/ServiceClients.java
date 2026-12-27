package badr.toubani.customerservice.signup;

import badr.toubani.common.security.ServiceTokenProvider;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

import java.time.Duration;

/** Client HTTP qui ajoute le jeton du compte de service a chaque appel. */
final class ServiceClients {

    private ServiceClients() { }

    static RestClient create(String baseUrl, ServiceTokenProvider tokens) {
        var factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(5));
        factory.setReadTimeout(Duration.ofSeconds(10));
        return RestClient.builder().baseUrl(baseUrl).requestFactory(factory)
                .requestInterceptor((request, body, execution) -> {
                    request.getHeaders().setBearerAuth(tokens.token());
                    return execution.execute(request, body);
                }).build();
    }
}
