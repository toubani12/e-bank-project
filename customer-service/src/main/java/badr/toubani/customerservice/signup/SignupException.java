package badr.toubani.customerservice.signup;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

/** Refus dont le message est destine au client. */
public class SignupException extends ResponseStatusException {

    public SignupException(HttpStatus status, String message) {
        super(status, message);
    }
}
