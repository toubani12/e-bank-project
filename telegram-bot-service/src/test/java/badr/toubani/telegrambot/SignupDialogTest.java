package badr.toubani.telegrambot;

import badr.toubani.telegrambot.chat.*;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class SignupDialogTest {

    private static final long USER = 42;

    private final SignupGateway signup = mock(SignupGateway.class);
    private final ChatOutput out = mock(ChatOutput.class);
    private final SignupDialog dialog = new SignupDialog(signup, out);

    @Test
    void onlySignupLinksAreTaken() {
        assertThat(SignupDialog.isSignupLink("/start signup_abc")).isTrue();
        assertThat(SignupDialog.isSignupLink("/start ABCDEFGHJK")).isFalse();
        assertThat(SignupDialog.isSignupLink("/start")).isFalse();
        assertThat(SignupDialog.isSignupLink("/credit")).isFalse();
    }

    @Test
    void asksForTheContactThenSendsTheCode() {
        when(signup.shareContact(USER, USER, "212612345678")).thenReturn("012345");
        dialog.onLink(USER, "/start signup_a-B_9");
        verify(signup).open("a-B_9", USER);
        verify(out).askContact(eq(USER), contains("Partager mon numéro"));

        dialog.onContact(USER, USER, "212612345678");
        verify(out).sendCode(eq(USER), contains("012345"));
    }

    @Test
    void refusalAndOutageAreExplainedWithoutCode() {
        when(signup.shareContact(USER, 43L, "212612345678"))
                .thenThrow(new CreditGateway.RejectedException("Ce contact n'est pas le vôtre"));
        when(signup.resend(USER)).thenThrow(new IllegalStateException("connexion refusee"));

        dialog.onContact(USER, 43L, "212612345678");
        dialog.onResend(USER);

        verify(out).send(USER, "Ce contact n'est pas le vôtre");
        verify(out).send(eq(USER), contains("indisponible"));
        verify(out, never()).sendCode(anyLong(), any());
    }
}
