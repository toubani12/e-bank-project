package badr.toubani.customerservice.signup;

import com.google.i18n.phonenumbers.NumberParseException;
import com.google.i18n.phonenumbers.PhoneNumberUtil;
import com.google.i18n.phonenumbers.PhoneNumberUtil.PhoneNumberFormat;

import java.util.Optional;

final class PhoneNumbers {

    private static final PhoneNumberUtil UTIL = PhoneNumberUtil.getInstance();

    private PhoneNumbers() { }

    /** Format E.164. Un numero sans indicatif est lu comme un numero marocain. */
    static Optional<String> normalize(String input) {
        if (input == null || input.length() > 30) return Optional.empty();
        try {
            var number = UTIL.parse(input, "MA");
            return UTIL.isValidNumber(number) ? Optional.of(UTIL.format(number, PhoneNumberFormat.E164)) : Optional.empty();
        } catch (NumberParseException e) {
            return Optional.empty();
        }
    }

    /** Telegram fournit le numero international, souvent sans le +. */
    static Optional<String> fromTelegram(String input) {
        return input == null ? Optional.empty() : normalize(input.startsWith("+") ? input : "+" + input);
    }
}
