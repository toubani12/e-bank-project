package badr.toubani.customerservice.signup;

import org.springframework.stereotype.Component;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;

/** Valeurs aleatoires de l'inscription et leurs empreintes. */
@Component
public class SignupSecrets {

    private final SecureRandom random = new SecureRandom();
    private final SecretKeySpec otpKey;

    public SignupSecrets(SignupProperties properties) {
        this.otpKey = new SecretKeySpec(properties.otpSecret().getBytes(StandardCharsets.UTF_8), "HmacSHA256");
    }

    /** 256 bits en base64url : 43 caracteres, admis dans un lien t.me (64 au plus avec le prefixe). */
    String newToken() {
        byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    String newOtp() {
        return "%06d".formatted(random.nextInt(1_000_000));
    }

    static String hash(String token) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest((token == null ? "" : token).getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }

    /** L'inscription entre dans le calcul : un code ne vaut que pour le navigateur qui l'a demandee. */
    String otpHash(String signupIdHash, String otp) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(otpKey);
            return HexFormat.of().formatHex(mac.doFinal((signupIdHash + ":" + otp).getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Comparaison en temps constant. */
    static boolean same(String a, String b) {
        return MessageDigest.isEqual(a.getBytes(StandardCharsets.UTF_8), b.getBytes(StandardCharsets.UTF_8));
    }
}
