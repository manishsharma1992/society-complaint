package com.mycity.runwal.notification.application.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.mycity.runwal.notification.application.port.WhatsApp;
import com.mycity.runwal.notification.domain.model.notice.Recipient;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class IncomingMessageServiceTest {

    private final List<String> texts = new ArrayList<>();
    private final List<Recipient> recipients = new ArrayList<>();
    private final WhatsApp whatsApp = new WhatsApp() {
        @Override
        public void sendTemplate(Recipient to, String template, List<String> bodyParams, String buttonParam) {
        }

        @Override
        public void sendText(Recipient to, String text) {
            recipients.add(to);
            texts.add(text);
        }
    };

    @Test
    void theReplyGoesBackToTheSender() {
        new IncomingMessageService((from, text) -> Optional.of("ok"), whatsApp).receive("919000000001", "hello");

        assertThat(recipients).containsExactly(new Recipient("919000000001", "en"));
        assertThat(texts).containsExactly("ok");
    }

    @Test
    void noReplyNoMessage() {
        new IncomingMessageService((from, text) -> Optional.empty(), whatsApp).receive("919000000001", "hello");

        assertThat(texts).isEmpty();
    }
}
