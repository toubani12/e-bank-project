package badr.toubani.customerservice;

import badr.toubani.customerservice.signup.AccountOpening;
import badr.toubani.customerservice.signup.SignupService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.util.List;
import java.util.Map;

import static org.hamcrest.Matchers.startsWith;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Seul /signup est public ; /internal exige le role des comptes de service. */
@SpringBootTest(properties = {"eureka.client.enabled=false", "keycloak.token-uri=http://localhost/token",
        "keycloak.admin-uri=http://localhost/admin", "keycloak.client-id=test", "keycloak.client-secret=test",
        "signup.otp-secret=test", "signup.bot-username=ebank_bot", "signup.max-per-minute=20",
        "signup.account-service-url=http://localhost", "signup.credit-service-url=http://localhost",
        "customer.params.x=1", "customer.params.y=2"})
@AutoConfigureMockMvc
class SignupAccessTest {

    private static final String BODY = "{\"telegramUserId\":42}";

    @Autowired MockMvc mvc;
    @MockitoBean SignupService signups;
    @MockitoBean AccountOpening opening;
    @MockitoBean JwtDecoder decoder;

    @Test
    void signupIsPublicAndWrongCodeIsExplained() throws Exception {
        mvc.perform(json(post("/signup"), "{\"firstName\":\"A\",\"lastName\":\"B\",\"phone\":\"x\"}"))
                .andExpect(status().isCreated());
        mvc.perform(json(post("/signup/verify"), "{\"signupId\":\"x\",\"otp\":\"1\"}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.detail").value(startsWith("Code incorrect")));
    }

    @Test
    void internalEndpointsNeedTheServiceRole() throws Exception {
        mvc.perform(json(post("/internal/signup/resend"), BODY)).andExpect(status().isUnauthorized());
        mvc.perform(json(post("/internal/signup/resend"), BODY).header("Authorization", token("CLIENT")))
                .andExpect(status().isForbidden());
        mvc.perform(json(post("/internal/signup/resend"), BODY).header("Authorization", token("SERVICE_INTERNE")))
                .andExpect(status().isOk());
        mvc.perform(get("/customers")).andExpect(status().isUnauthorized());
    }

    private String token(String role) {
        when(decoder.decode(role)).thenReturn(Jwt.withTokenValue(role).header("alg", "none").subject("s")
                .claim("preferred_username", "test").claim("realm_access", Map.of("roles", List.of(role))).build());
        return "Bearer " + role;
    }

    private static MockHttpServletRequestBuilder json(MockHttpServletRequestBuilder request, String body) {
        return request.contentType(MediaType.APPLICATION_JSON).content(body);
    }
}
