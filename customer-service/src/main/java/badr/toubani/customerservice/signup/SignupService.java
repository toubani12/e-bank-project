package badr.toubani.customerservice.signup;

import badr.toubani.customerservice.entities.Customer;
import badr.toubani.customerservice.entities.OtpSend;
import badr.toubani.customerservice.entities.Signup;
import badr.toubani.customerservice.entities.Signup.Status;
import badr.toubani.customerservice.repository.CustomerRepository;
import badr.toubani.customerservice.repository.OtpSendRepository;
import badr.toubani.customerservice.repository.SignupRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;

/** Etapes de l'inscription enregistrees en base. Les appels aux autres services sont dans AccountOpening. */
@Service
@Transactional
public class SignupService {

    static final int MAX_ATTEMPTS = 5;
    static final int MAX_CODES_PER_HOUR = 3;
    static final Duration STEP_VALIDITY = Duration.ofMinutes(15);
    static final Duration OTP_VALIDITY = Duration.ofMinutes(5);
    static final Duration RESEND_DELAY = Duration.ofSeconds(60);
    private static final String NAME = "[\\p{L}\\p{M}][\\p{L}\\p{M} .'’-]{0,49}";

    private final SignupRepository signups;
    private final OtpSendRepository sends;
    private final CustomerRepository customers;
    private final SignupSecrets secrets;
    private final SignupProperties properties;
    private final Clock clock;

    public SignupService(SignupRepository signups, OtpSendRepository sends, CustomerRepository customers,
                         SignupSecrets secrets, SignupProperties properties, Clock clock) {
        this.signups = signups;
        this.sends = sends;
        this.customers = customers;
        this.secrets = secrets;
        this.properties = properties;
        this.clock = clock;
    }

    public record Started(String signupId, String telegramUrl, Instant expiresAt) { }

    /** Meme reponse que le numero ait deja un compte ou non : seul son titulaire l'apprend, dans Telegram. */
    public Started start(String firstName, String lastName, String phone) {
        String first = name(firstName);
        String last = name(lastName);
        String e164 = PhoneNumbers.normalize(phone).orElseThrow(() ->
                new SignupException(HttpStatus.BAD_REQUEST, "Numéro de téléphone invalide"));
        if (properties.botUsername() == null || properties.botUsername().isBlank()) {
            throw new SignupException(HttpStatus.SERVICE_UNAVAILABLE, "L'inscription est momentanément indisponible");
        }
        Instant now = clock.instant();
        if (signups.countByCreatedAtAfter(now.minusSeconds(60)) >= properties.maxPerMinute()) {
            throw new SignupException(HttpStatus.TOO_MANY_REQUESTS, "Trop d'inscriptions en cours. Réessayez dans une minute");
        }
        signups.deleteExpiredBefore(now.minus(Duration.ofDays(1)));
        sends.deleteOlderThan(now.minus(Duration.ofDays(1)));

        String signupId = secrets.newToken();
        String token = secrets.newToken();
        Signup signup = signups.save(Signup.builder()
                .idHash(SignupSecrets.hash(signupId)).tokenHash(SignupSecrets.hash(token))
                .firstName(first).lastName(last).phone(e164)
                .status(Status.STARTED).createdAt(now).expiresAt(now.plus(STEP_VALIDITY))
                .build());
        return new Started(signupId, "https://t.me/" + properties.botUsername() + "?start=signup_" + token,
                signup.getExpiresAt());
    }

    /** Le compte Telegram qui ouvre le lien est le seul a pouvoir continuer. */
    public void open(String token, long telegramUserId) {
        Instant now = clock.instant();
        if (signups.open(SignupSecrets.hash(token), telegramUserId, now, now.plus(STEP_VALIDITY)) == 0) {
            throw new SignupException(HttpStatus.BAD_REQUEST,
                    "Ce lien d'inscription est expiré ou déjà utilisé. Recommencez depuis le site");
        }
    }

    /** @return le code a envoyer dans la conversation privee */
    public String shareContact(long telegramUserId, Long contactUserId, String contactPhone) {
        if (contactUserId == null || contactUserId != telegramUserId) {
            throw new SignupException(HttpStatus.BAD_REQUEST,
                    "Ce contact n'est pas le vôtre. Utilisez le bouton Partager mon numéro");
        }
        Signup signup = current(telegramUserId, Status.OPENED, Status.CODE_SENT);
        if (!PhoneNumbers.fromTelegram(contactPhone).filter(signup.getPhone()::equals).isPresent()) {
            throw new SignupException(HttpStatus.BAD_REQUEST,
                    "Votre numéro Telegram ne correspond pas à celui saisi sur le site. Recommencez avec le bon numéro");
        }
        if (customers.existsByPhoneAndActiveTrue(signup.getPhone())) {
            throw new SignupException(HttpStatus.CONFLICT,
                    "Vous avez déjà un compte E-Bank avec ce numéro. Connectez-vous depuis le site");
        }
        return newCode(signup);
    }

    public String resend(long telegramUserId) {
        return newCode(current(telegramUserId, Status.CODE_SENT));
    }

    /** Ne leve pas d'exception sur un code faux : elle annulerait le decompte des essais. */
    public boolean verify(String signupId, String otp) {
        Instant now = clock.instant();
        Signup signup = signups.findForUpdate(SignupSecrets.hash(signupId)).orElse(null);
        if (signup == null || otp == null || signup.getStatus() != Status.CODE_SENT
                || !signup.getOtpExpiresAt().isAfter(now) || signup.getOtpAttempts() >= MAX_ATTEMPTS) {
            return false;
        }
        signup.setOtpAttempts(signup.getOtpAttempts() + 1);
        if (!SignupSecrets.same(signup.getOtpHash(), secrets.otpHash(signup.getIdHash(), otp.strip()))) return false;
        signup.setOtpHash(null);
        signup.setStatus(Status.VERIFIED);
        signup.setExpiresAt(now.plus(STEP_VALIDITY));
        return true;
    }

    /** Inscription dont le code est valide. Elle reste reprenable jusqu'a son expiration si la creation echoue. */
    @Transactional(readOnly = true)
    public Signup verified(String signupId) {
        Signup signup = signups.findById(SignupSecrets.hash(signupId)).orElse(null);
        if (signup != null && signup.getStatus() == Status.COMPLETED) throw alreadyOpened();
        if (signup == null || signup.getStatus() != Status.VERIFIED || !signup.getExpiresAt().isAfter(clock.instant())) {
            throw new SignupException(HttpStatus.BAD_REQUEST, "Cette inscription a expiré. Recommencez depuis le début");
        }
        if (customers.existsByPhoneAndActiveTrue(signup.getPhone())) throw alreadyOpened();
        return signup;
    }

    public Customer saveCustomer(Signup signup) {
        Customer customer = customers.findByPhone(signup.getPhone()).orElseGet(Customer::new);
        customer.setPhone(signup.getPhone());
        customer.setUsername(signup.getPhone());
        customer.setFirstName(signup.getFirstName());
        customer.setLastName(signup.getLastName());
        return customers.save(customer);
    }

    public void finish(Signup signup) {
        customers.findByPhone(signup.getPhone()).ifPresent(c -> c.setActive(true));
        signups.findById(signup.getIdHash()).ifPresent(s -> s.setStatus(Status.COMPLETED));
    }

    static SignupException alreadyOpened() {
        return new SignupException(HttpStatus.CONFLICT,
                "Votre compte est déjà créé. Connectez-vous avec le mot de passe déjà choisi");
    }

    private Signup current(long telegramUserId, Status... statuses) {
        return signups.findByTelegramUserIdAndStatusInAndExpiresAtAfterOrderByExpiresAtDesc(
                        telegramUserId, List.of(statuses), clock.instant()).stream().findFirst()
                .orElseThrow(() -> new SignupException(HttpStatus.BAD_REQUEST,
                        "Aucune inscription en cours. Ouvrez le lien affiché sur le site"));
    }

    private String newCode(Signup signup) {
        Instant now = clock.instant();
        List<OtpSend> recent = sends.findByPhoneAndSentAtAfterOrderBySentAtDesc(signup.getPhone(), now.minus(Duration.ofHours(1)));
        if (recent.size() >= MAX_CODES_PER_HOUR) {
            throw new SignupException(HttpStatus.TOO_MANY_REQUESTS,
                    "Trois codes ont déjà été envoyés. Réessayez dans une heure");
        }
        if (!recent.isEmpty() && recent.getFirst().getSentAt().plus(RESEND_DELAY).isAfter(now)) {
            throw new SignupException(HttpStatus.TOO_MANY_REQUESTS,
                    "Un code vient d'être envoyé. Attendez une minute avant d'en demander un autre");
        }
        String otp = secrets.newOtp();
        signup.setOtpHash(secrets.otpHash(signup.getIdHash(), otp));
        signup.setOtpExpiresAt(now.plus(OTP_VALIDITY));
        signup.setOtpAttempts(0);
        signup.setStatus(Status.CODE_SENT);
        signup.setExpiresAt(now.plus(STEP_VALIDITY));
        sends.save(new OtpSend(signup.getPhone(), now));
        return otp;
    }

    private static String name(String value) {
        String name = value == null ? "" : value.strip();
        if (!name.matches(NAME)) {
            throw new SignupException(HttpStatus.BAD_REQUEST, "Indiquez un prénom et un nom valides, 50 caractères au plus");
        }
        return name;
    }
}
