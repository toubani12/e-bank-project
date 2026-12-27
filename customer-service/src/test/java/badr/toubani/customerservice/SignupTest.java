package badr.toubani.customerservice;

import badr.toubani.customerservice.entities.Customer;
import badr.toubani.customerservice.entities.Signup;
import badr.toubani.customerservice.repository.*;
import badr.toubani.customerservice.signup.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.ResourceAccessException;

import java.time.*;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/** Sans transaction de test : chaque appel est valide en base, comme en production. */
@DataJpaTest
@Transactional(propagation = Propagation.NOT_SUPPORTED)
@Import({SignupService.class, SignupSecrets.class, AccountOpening.class, SignupTest.Config.class})
class SignupTest {

    private static final long SALMA = 42;
    private static final long OTHER = 43;
    private static final String PHONE = "+212612345678";
    private static final String PASSWORD = "motdepasse10";

    /** Horloge avancee par les tests. */
    static class TestClock extends Clock {
        Instant now;
        @Override public Instant instant() { return now; }
        @Override public ZoneId getZone() { return ZoneOffset.UTC; }
        @Override public Clock withZone(ZoneId zone) { return this; }
    }

    @TestConfiguration
    static class Config {
        @Bean TestClock clock() { return new TestClock(); }
        @Bean SignupProperties signupProperties() { return new SignupProperties("ebank_bot", "secret-de-test", 20, "", ""); }
    }

    @Autowired SignupService service;
    @Autowired AccountOpening opening;
    @Autowired SignupRepository signups;
    @Autowired OtpSendRepository sends;
    @Autowired CustomerRepository customers;
    @Autowired TestClock clock;
    @MockitoBean KeycloakUsers users;
    @MockitoBean BankingServices banking;

    @BeforeEach
    void setUp() {
        signups.deleteAll();
        sends.deleteAll();
        customers.deleteAll();
        clock.now = Instant.parse("2026-12-27T10:00:00Z");
        when(users.findOrCreate(any())).thenReturn(new KeycloakUsers.User("kc-1", false));
    }

    @Test
    void phoneIsNormalizedAndSecretsAreStoredHashed() {
        var started = service.start(" Salma ", "Bennani", "06 12 34 56 78");
        service.open(token(started), SALMA);
        String otp = service.shareContact(SALMA, SALMA, "212612345678");

        Signup saved = signups.findAll().getFirst();
        assertThat(saved.getPhone()).isEqualTo(PHONE);
        assertThat(saved.getFirstName()).isEqualTo("Salma");
        assertThat(otp).matches("\\d{6}");
        assertThat(saved.getIdHash() + saved.getTokenHash() + saved.getOtpHash())
                .doesNotContain(started.signupId(), token(started), otp);
        assertThat(("signup_" + token(started)).length()).isLessThanOrEqualTo(64);
    }

    @Test
    void invalidPhoneOrNameIsRejected() {
        assertThatThrownBy(() -> service.start("Salma", "Bennani", "+21261")).hasMessageContaining("téléphone invalide");
        assertThatThrownBy(() -> service.start("<b>", "Bennani", PHONE)).hasMessageContaining("prénom");
    }

    @Test
    void linkWorksOnceAndExpiresAfterFifteenMinutes() {
        var first = start();
        service.open(token(first), SALMA);
        assertThatThrownBy(() -> service.open(token(first), OTHER)).hasMessageContaining("déjà utilisé");

        var second = start();
        advance(Duration.ofMinutes(15));
        assertThatThrownBy(() -> service.open(token(second), SALMA)).hasMessageContaining("expiré");
    }

    @Test
    void someoneElsesContactIsRefused() {
        service.open(token(start()), SALMA);

        assertThatThrownBy(() -> service.shareContact(SALMA, OTHER, PHONE)).hasMessageContaining("pas le vôtre");
        assertThatThrownBy(() -> service.shareContact(SALMA, null, PHONE)).hasMessageContaining("pas le vôtre");
        assertThat(sends.count()).isZero();
    }

    @Test
    void anotherPhoneIsRefused() {
        service.open(token(start()), SALMA);

        assertThatThrownBy(() -> service.shareContact(SALMA, SALMA, "212699999999")).hasMessageContaining("ne correspond pas");
        assertThat(sends.count()).isZero();
    }

    @Test
    void existingPhoneGetsTheSameResponseOnTheSiteAndNoCodeInTelegram() {
        customers.save(Customer.builder().username(PHONE).phone(PHONE).active(true).build());
        var started = start();
        assertThat(started.telegramUrl()).startsWith("https://t.me/ebank_bot?start=signup_");
        service.open(token(started), SALMA);

        assertThatThrownBy(() -> service.shareContact(SALMA, SALMA, PHONE)).hasMessageContaining("déjà un compte");
        assertThat(sends.count()).isZero();
        assertThat(service.verify(started.signupId(), "000000")).isFalse();
    }

    @Test
    void codeExpiresAfterFiveMinutes() {
        var started = start();
        String otp = receiveCode(started);
        advance(Duration.ofMinutes(5));

        assertThat(service.verify(started.signupId(), otp)).isFalse();
    }

    @Test
    void codeWorksOnceAndOnlyForItsOwnSignup() {
        var mine = start();
        var other = start();
        String otp = receiveCode(mine);

        assertThat(service.verify(other.signupId(), otp)).isFalse();
        assertThat(service.verify("inconnu", otp)).isFalse();
        assertThat(service.verify(mine.signupId(), otp)).isTrue();
        assertThat(service.verify(mine.signupId(), otp)).isFalse();
    }

    @Test
    void fifthWrongCodeBlocksTheRightOne() {
        var started = start();
        String otp = receiveCode(started);
        for (int i = 0; i < 4; i++) assertThat(service.verify(started.signupId(), wrong(otp))).isFalse();
        assertThat(signups.findAll().getFirst().getOtpAttempts()).isEqualTo(4);
        assertThat(service.verify(started.signupId(), wrong(otp))).isFalse();

        assertThat(service.verify(started.signupId(), otp)).isFalse();
    }

    @Test
    void parallelAttemptsAreAllCounted() throws Exception {
        var started = start();
        String otp = receiveCode(started);
        try (var pool = Executors.newFixedThreadPool(8)) {
            pool.invokeAll(IntStream.range(0, 20)
                    .<Callable<Boolean>>mapToObj(i -> () -> service.verify(started.signupId(), wrong(otp))).toList());
        }

        assertThat(signups.findAll().getFirst().getOtpAttempts()).isEqualTo(5);
        assertThat(service.verify(started.signupId(), otp)).isFalse();
    }

    @Test
    void resendWaitsOneMinuteAndStopsAfterThreeCodesPerHourAndPhone() {
        var started = start();
        String first = receiveCode(started);
        assertThatThrownBy(() -> service.resend(SALMA)).hasMessageContaining("Attendez une minute");
        advance(Duration.ofSeconds(60));
        String second = service.resend(SALMA);
        if (!first.equals(second)) assertThat(service.verify(started.signupId(), first)).isFalse();
        advance(Duration.ofSeconds(60));
        service.resend(SALMA);
        advance(Duration.ofSeconds(60));
        assertThatThrownBy(() -> service.resend(SALMA)).hasMessageContaining("Trois codes");

        // recommencer l'inscription ne remet pas le compteur a zero
        service.open(token(start()), SALMA);
        assertThatThrownBy(() -> service.shareContact(SALMA, SALMA, PHONE)).hasMessageContaining("Trois codes");
        advance(Duration.ofHours(1));
        service.open(token(start()), SALMA);
        assertThat(service.shareContact(SALMA, SALMA, PHONE)).matches("\\d{6}");
    }

    @Test
    void signupsAreLimitedGlobally() {
        for (int i = 0; i < 20; i++) start();
        assertThatThrownBy(this::start).hasMessageContaining("Trop d'inscriptions");
        advance(Duration.ofSeconds(61));
        start();
    }

    @Test
    void passwordNeedsAVerifiedCodeAndTenCharacters() {
        var started = start();
        String otp = receiveCode(started);
        assertThatThrownBy(() -> opening.complete(started.signupId(), PASSWORD)).hasMessageContaining("expiré");
        service.verify(started.signupId(), otp);
        assertThatThrownBy(() -> opening.complete(started.signupId(), "123456789")).hasMessageContaining("10 à 128");
        verifyNoInteractions(users);
    }

    @Test
    void keycloakAccountIsEnabledLast() {
        String id = verifiedSignup();
        opening.complete(id, PASSWORD);

        Customer customer = customers.findByPhone(PHONE).orElseThrow();
        assertThat(customer.isActive()).isTrue();
        assertThat(customer.getUsername()).isEqualTo(PHONE);
        var order = inOrder(users, banking);
        order.verify(users).findOrCreate(any());
        order.verify(users).setPassword("kc-1", PASSWORD);
        order.verify(users).grantClientRole("kc-1");
        order.verify(banking).openAccounts(customer.getId());
        order.verify(banking).linkTelegram(SALMA, "kc-1", PHONE, "Salma Bennani");
        order.verify(users).enable("kc-1");
        assertThatThrownBy(() -> opening.complete(id, PASSWORD)).hasMessageContaining("déjà créé");
    }

    @Test
    void failureInTheMiddleCanBeRetriedWithoutDuplicate() {
        String id = verifiedSignup();
        doThrow(new ResourceAccessException("arret")).doNothing().when(banking).linkTelegram(anyLong(), any(), any(), any());

        assertThatThrownBy(() -> opening.complete(id, PASSWORD)).hasMessageContaining("Réessayez");
        verify(users, never()).enable(any());
        assertThat(customers.findByPhone(PHONE).orElseThrow().isActive()).isFalse();

        opening.complete(id, PASSWORD);
        verify(users).enable("kc-1");
        assertThat(customers.count()).isEqualTo(1);
    }

    @Test
    void abandonedFailureDoesNotLockThePhone() {
        String id = verifiedSignup();
        doThrow(new ResourceAccessException("arret")).doNothing().when(banking).openAccounts(anyLong());
        assertThatThrownBy(() -> opening.complete(id, PASSWORD)).hasMessageContaining("Réessayez");

        advance(Duration.ofHours(2));
        assertThatThrownBy(() -> opening.complete(id, PASSWORD)).hasMessageContaining("expiré");
        opening.complete(verifiedSignup(), PASSWORD);
        assertThat(customers.count()).isEqualTo(1);
        assertThat(customers.findByPhone(PHONE).orElseThrow().isActive()).isTrue();
    }

    @Test
    void enabledKeycloakAccountKeepsItsPassword() {
        String id = verifiedSignup();
        when(users.findOrCreate(any())).thenReturn(new KeycloakUsers.User("kc-1", true));

        assertThatThrownBy(() -> opening.complete(id, PASSWORD)).hasMessageContaining("déjà créé");
        verify(users, never()).setPassword(any(), any());
        verifyNoInteractions(banking);
    }

    private SignupService.Started start() {
        return service.start("Salma", "Bennani", PHONE);
    }

    private String receiveCode(SignupService.Started started) {
        service.open(token(started), SALMA);
        return service.shareContact(SALMA, SALMA, PHONE);
    }

    private String verifiedSignup() {
        var started = start();
        assertThat(service.verify(started.signupId(), receiveCode(started))).isTrue();
        return started.signupId();
    }

    private void advance(Duration duration) {
        clock.now = clock.now.plus(duration);
    }

    private static String token(SignupService.Started started) {
        return started.telegramUrl().substring(started.telegramUrl().indexOf("signup_") + 7);
    }

    private static String wrong(String otp) {
        return otp.equals("000000") ? "111111" : "000000";
    }
}
