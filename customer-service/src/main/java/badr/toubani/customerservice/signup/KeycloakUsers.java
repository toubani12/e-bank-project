package badr.toubani.customerservice.signup;

import badr.toubani.common.security.ServiceTokenProvider;
import badr.toubani.customerservice.entities.Signup;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.List;
import java.util.Map;

/** API d'administration de Keycloak, avec un compte de service limite au role manage-users. */
@Component
public class KeycloakUsers {

    private static final ParameterizedTypeReference<List<Map<String, Object>>> LIST = new ParameterizedTypeReference<>() { };
    private static final ParameterizedTypeReference<Map<String, Object>> OBJECT = new ParameterizedTypeReference<>() { };

    private final RestClient http;

    public KeycloakUsers(@Value("${keycloak.admin-uri}") String adminUri, ServiceTokenProvider tokens) {
        this.http = ServiceClients.create(adminUri, tokens);
    }

    public record User(String id, boolean enabled) { }

    /** Cree le compte desactive s'il n'existe pas. */
    public User findOrCreate(Signup signup) {
        User existing = find(signup.getPhone());
        if (existing != null) return existing;
        http.post().uri("/users").body(Map.of("username", signup.getPhone(), "firstName", signup.getFirstName(),
                "lastName", signup.getLastName(), "enabled", false)).retrieve().toBodilessEntity();
        return find(signup.getPhone());
    }

    public void setPassword(String id, String password) {
        http.put().uri("/users/{id}/reset-password", id)
                .body(Map.of("type", "password", "value", password, "temporary", false)).retrieve().toBodilessEntity();
    }

    public void grantClientRole(String id) {
        // la liste ne contient que les roles pas encore attribues
        var missing = http.get().uri("/users/{id}/role-mappings/realm/available", id).retrieve().body(LIST).stream()
                .filter(role -> "CLIENT".equals(role.get("name"))).toList();
        if (!missing.isEmpty()) {
            http.post().uri("/users/{id}/role-mappings/realm", id).body(missing).retrieve().toBodilessEntity();
        }
    }

    public void enable(String id) {
        // representation complete : un champ absent serait efface
        Map<String, Object> user = http.get().uri("/users/{id}", id).retrieve().body(OBJECT);
        user.put("enabled", true);
        http.put().uri("/users/{id}", id).body(user).retrieve().toBodilessEntity();
    }

    private User find(String username) {
        return http.get().uri("/users?exact=true&username={username}", username).retrieve().body(LIST).stream()
                .findFirst().map(u -> new User((String) u.get("id"), (Boolean) u.get("enabled"))).orElse(null);
    }
}
