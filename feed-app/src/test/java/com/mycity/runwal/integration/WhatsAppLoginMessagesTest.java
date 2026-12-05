package com.mycity.runwal.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.mycity.runwal.identity.application.service.WhatsAppLoginService;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class WhatsAppLoginMessagesTest {

    @Test
    void aLoginMessageIsConfirmedAndAnswered() {
        WhatsAppLoginService login = mock(WhatsAppLoginService.class);
        when(login.confirm("919876543210", "Log me in: ABCD-2345")).thenReturn(Optional.of("You're logged in"));

        assertThat(new WhatsAppLoginMessages(login).replyTo("919876543210", "Log me in: ABCD-2345"))
                .contains("You're logged in");
    }
}
