package badr.toubani.telegrambot;

import badr.toubani.telegrambot.chat.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class ConversationTest {

    private static final long USER = 42;

    private final CreditGateway credit = mock(CreditGateway.class);
    private final ChatOutput out = mock(ChatOutput.class);
    private Conversation conversation;

    @BeforeEach
    void setUp() {
        conversation = new Conversation(credit, out,
                new CreditLimits(new BigDecimal("1000"), new BigDecimal("500000"), 6, 84));
        when(credit.customerName(USER)).thenReturn("Badr Eddine");
    }

    @Test
    void submitsOnlyAfterConfirmationAndOnlyOnce() {
        when(credit.submit(anyLong(), any(), anyInt(), anyString())).thenReturn("CR-1");
        String draft = fillRequest();
        verify(credit, never()).submit(anyLong(), any(), anyInt(), anyString());

        conversation.onButton(USER, "confirm:" + draft);
        conversation.onButton(USER, "confirm:" + draft);

        verify(credit, times(1)).submit(USER, new BigDecimal("50000"), 24, draft);
        verify(out).send(eq(USER), contains("CR-1"));
    }

    @Test
    void cancelledOrInterruptedConversationSubmitsNothing() {
        String cancelled = fillRequest();
        conversation.onButton(USER, "cancel:" + cancelled);
        conversation.onButton(USER, "confirm:" + cancelled);

        String replaced = fillRequest();
        conversation.onText(USER, "/credit");
        conversation.onButton(USER, "confirm:" + replaced);

        verify(credit, never()).submit(anyLong(), any(), anyInt(), anyString());
    }

    @Test
    void retriesWithTheSameConfirmationWhenTheServiceIsDown() {
        when(credit.submit(anyLong(), any(), anyInt(), anyString()))
                .thenThrow(new IllegalStateException("connexion refusee")).thenReturn("CR-1");
        String draft = fillRequest();

        conversation.onButton(USER, "confirm:" + draft);
        verify(out).send(eq(USER), contains("indisponible"));
        conversation.onButton(USER, "confirm:" + draft);

        verify(credit, times(2)).submit(USER, new BigDecimal("50000"), 24, draft);
        verify(out).send(eq(USER), contains("CR-1"));
    }

    @Test
    void asksAgainWhenTheAnswerIsInvalid() {
        conversation.onText(USER, "/credit");
        conversation.onText(USER, "beaucoup");
        verify(out).send(eq(USER), contains("Montant non valable"));
        conversation.onText(USER, "50 000 DH");
        conversation.onText(USER, "200");
        verify(out).send(eq(USER), contains("Durée non valable"));
    }

    private String fillRequest() {
        clearInvocations(out);
        conversation.onText(USER, "/credit");
        conversation.onText(USER, "50 000");
        conversation.onText(USER, "24 mois");
        var id = ArgumentCaptor.forClass(String.class);
        verify(out).askConfirmation(eq(USER), contains("50000 DH"), id.capture());
        assertThat(id.getValue()).isNotBlank();
        return id.getValue();
    }
}
