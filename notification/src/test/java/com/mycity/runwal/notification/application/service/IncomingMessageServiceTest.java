package com.mycity.runwal.notification.application.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.mycity.runwal.notification.application.port.IncomingMessages;
import com.mycity.runwal.notification.application.port.WhatsApp;
import com.mycity.runwal.notification.domain.model.notice.Recipient;
import com.mycity.runwal.notification.domain.model.notice.Reply;
import com.mycity.runwal.notification.domain.model.notice.ReplyButton;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class IncomingMessageServiceTest {

    private final List<String> texts = new ArrayList<>();
    private final List<String> buttoned = new ArrayList<>();
    private final List<Recipient> recipients = new ArrayList<>();
    private final WhatsApp whatsApp = new WhatsApp() {
        @Override
        public void sendTemplate(Recipient to, String template, List<String> bodyParams, String buttonParam) {
        }

        @Override
        public void sendTemplateWithReplyButton(Recipient to, String template, List<String> params,
                                                String value) {
        }

        @Override
        public void sendButtons(Recipient to, String text, List<ReplyButton> buttons) {
            buttoned.add(to + text + buttons);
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

    private static IncomingMessages answeringTapsWith(Reply reply) {
        return new IncomingMessages() {
            @Override
            public Optional<String> replyTo(String fromDigits, String text) {
                return Optional.empty();
            }

            @Override
            public Optional<Reply> replyToTap(String fromDigits, String value) {
                return Optional.ofNullable(reply);
            }
        };
    }

    @Test
    void aTapIsAnsweredWithButtonsOrWithText() {
        List<ReplyButton> yes = List.of(new ReplyButton("yes", "Yes"));
        new IncomingMessageService(answeringTapsWith(new Reply("Sure?", yes)), whatsApp).receiveTap("919000000001", "ask");
        new IncomingMessageService(answeringTapsWith(new Reply("Done", List.of())), whatsApp).receiveTap("919000000001", "yes");

        assertThat(buttoned).containsExactly(new Recipient("919000000001", "en") + "Sure?" + yes);
        assertThat(texts).containsExactly("Done");
    }

    @Test
    void anAppWithoutButtonsDoesNotAnswerTaps() {
        new IncomingMessageService((from, text) -> Optional.of("ok"), whatsApp).receiveTap("919000000001", "ask");

        assertThat(texts).isEmpty();
        assertThat(buttoned).isEmpty();
    }

    @Test
    void noReplyNoMessage() {
        new IncomingMessageService((from, text) -> Optional.empty(), whatsApp).receive("919000000001", "hello");

        assertThat(texts).isEmpty();
    }
}
