package com.mycity.runwal.notification.application.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.mycity.runwal.notification.application.port.WhatsApp;
import com.mycity.runwal.notification.domain.model.notice.Notice;
import com.mycity.runwal.notification.domain.model.notice.NoticeKind;
import com.mycity.runwal.notification.domain.model.notice.Recipient;
import com.mycity.runwal.notification.domain.model.notice.ReplyButton;
import com.mycity.runwal.shared.id.UserId;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class NotificationServiceTest {

    record Sent(Recipient to, String template, List<String> params, String button) {
    }

    private final List<Sent> sent = new ArrayList<>();

    private WhatsApp recorder() {
        return new WhatsApp() {
            @Override
            public void sendTemplate(Recipient to, String template, List<String> params, String button) {
                sent.add(new Sent(to, template, params, button));
            }

            @Override
            public void sendTemplateWithReplyButton(Recipient to, String template, List<String> params,
                                                    String value) {
                sent.add(new Sent(to, template, params, "reply:" + value));
            }

            @Override
            public void sendButtons(Recipient to, String text, List<ReplyButton> buttons) {
            }

            @Override
            public void sendText(Recipient to, String text) {
            }
        };
    }

    private final Map<UserId, Recipient> optedIn = Map.of(new UserId(10), new Recipient("919876543210", "mr"));
    private final NotificationService service = new NotificationService(
            user -> Optional.ofNullable(optedIn.get(user)),
            recorder(), List.of());

    @Test
    void anOptedInUserIsToldInTheirLanguage() {
        service.tell(new UserId(10), new Notice(NoticeKind.COMPLAINT_RESOLVED, 42, List.of("Leak")));

        assertThat(sent).containsExactly(new Sent(new Recipient("919876543210", "mr"), "complaint_resolved_v2",
                List.of("Leak"), "42"));
    }

    @Test
    void someoneWhoDidNotOptInIsNotTold() {
        service.tell(new UserId(11), new Notice(NoticeKind.COMPLAINT_RESOLVED, 42, List.of("Leak")));

        assertThat(sent).isEmpty();
    }

    @Test
    void aReviewerWhoOptedInIsToldOfASignUp() {
        service.tellOfSignUp(new UserId(10), "Asha\n\tPatil ", "B2-503", "+919000000007", "signup:ask:1:100:667");
        service.tellOfSignUp(new UserId(11), "Asha Patil", "B2-503", "+919000000007", "signup:ask:1:100:667");

        assertThat(sent).containsExactly(new Sent(new Recipient("919876543210", "mr"), "signup_waiting",
                List.of("Asha Patil", "B2-503", "+919000000007"), "reply:signup:ask:1:100:667"));
    }

    @Test
    void loginCodesGoToThePhoneInEnglish() {
        service.sendLoginCode("+919000000001", "123456");

        assertThat(sent).containsExactly(new Sent(new Recipient("919000000001", "en"), "login_code",
                List.of("123456"), "123456"));
    }

    @Test
    void anAlertGoesToEveryAlertPhoneInEnglishWithoutValues() {
        NotificationService alerting = new NotificationService(user -> Optional.empty(),
                recorder(),
                List.of(" +91 90000 00001", "", "919000000002 "));

        alerting.alert(NoticeKind.FEED_POST_WAITING);

        assertThat(sent).containsExactly(
                new Sent(new Recipient("919000000001", "en"), "feed_post_waiting", List.of(), null),
                new Sent(new Recipient("919000000002", "en"), "feed_post_waiting", List.of(), null));
    }

    @Test
    void withoutAlertPhonesNobodyIsAlerted() {
        service.alert(NoticeKind.FEED_POST_WAITING);

        assertThat(sent).isEmpty();
    }

    @Test
    void anAlertPhoneWithoutTheCountryCodeIsAnIndianNumber() {
        NotificationService alerting = new NotificationService(user -> Optional.empty(),
                recorder(),
                List.of("90000 00001"));

        alerting.alert(NoticeKind.FEED_POST_WAITING);

        assertThat(sent).extracting(Sent::to).containsExactly(new Recipient("919000000001", "en"));
    }
}
