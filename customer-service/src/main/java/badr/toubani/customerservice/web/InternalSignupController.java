package badr.toubani.customerservice.web;

import badr.toubani.customerservice.signup.SignupService;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

/** Etapes relayees par le chatbot. Acces limite au role SERVICE_INTERNE par ResourceServerConfig. */
@RestController
@RequestMapping("/internal/signup")
public class InternalSignupController {

    private final SignupService signups;

    public InternalSignupController(SignupService signups) {
        this.signups = signups;
    }

    public record Opening(String token, long telegramUserId) { }

    public record Contact(long telegramUserId, Long contactUserId, String phone) { }

    public record Resend(long telegramUserId) { }

    public record Code(String otp) { }

    @PostMapping("/open")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void open(@RequestBody Opening body) {
        signups.open(body.token(), body.telegramUserId());
    }

    @PostMapping("/contact")
    public Code contact(@RequestBody Contact body) {
        return new Code(signups.shareContact(body.telegramUserId(), body.contactUserId(), body.phone()));
    }

    @PostMapping("/resend")
    public Code resend(@RequestBody Resend body) {
        return new Code(signups.resend(body.telegramUserId()));
    }
}
