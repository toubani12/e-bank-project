package badr.toubani.customerservice.web;

import badr.toubani.customerservice.signup.AccountOpening;
import badr.toubani.customerservice.signup.SignupException;
import badr.toubani.customerservice.signup.SignupService;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

/** Etapes publiques. Le signupId, connu du seul navigateur qui a commence, tient lieu d'identification. */
@RestController
@RequestMapping("/signup")
public class SignupController {

    private final SignupService signups;
    private final AccountOpening opening;

    public SignupController(SignupService signups, AccountOpening opening) {
        this.signups = signups;
        this.opening = opening;
    }

    public record NewSignup(String firstName, String lastName, String phone) { }

    public record Otp(String signupId, String otp) { }

    public record Password(String signupId, String password) { }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public SignupService.Started start(@RequestBody NewSignup body) {
        return signups.start(body.firstName(), body.lastName(), body.phone());
    }

    @PostMapping("/verify")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void verify(@RequestBody Otp body) {
        if (!signups.verify(body.signupId(), body.otp())) {
            throw new SignupException(HttpStatus.BAD_REQUEST,
                    "Code incorrect ou expiré. Après 5 essais, demandez un nouveau code dans Telegram");
        }
    }

    @PostMapping("/complete")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void complete(@RequestBody Password body) {
        opening.complete(body.signupId(), body.password());
    }
}
