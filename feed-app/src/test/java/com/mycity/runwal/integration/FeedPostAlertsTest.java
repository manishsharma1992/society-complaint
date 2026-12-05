package com.mycity.runwal.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import com.mycity.runwal.feed.domain.event.PostSubmitted;
import com.mycity.runwal.feed.domain.model.post.PostId;
import com.mycity.runwal.identity.application.service.WhatsAppLoginService;
import com.mycity.runwal.notification.application.port.IncomingMessages;
import com.mycity.runwal.notification.application.service.NotificationService;
import com.mycity.runwal.notification.domain.model.notice.NoticeKind;
import com.mycity.runwal.shared.id.SocietyId;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;

class FeedPostAlertsTest {

    @Test
    void aSubmittedPostAlertsTheModerators() {
        NotificationService notifications = mock(NotificationService.class);

        new FeedPostAlerts(notifications).on(new PostSubmitted(new PostId(7), new SocietyId(1),
                Instant.parse("2026-12-05T08:00:00Z")));

        verify(notifications).alert(NoticeKind.FEED_POST_WAITING);
    }

    /** The notification module, as the feed app's scan finds it. */
    @Configuration
    @ComponentScan("com.mycity.runwal.notification")
    static class NotificationModule {
    }

    @Test
    void theFeedAppHasEverythingTheNotificationModuleNeeds() {
        new ApplicationContextRunner()
                .withBean(WhatsAppLoginService.class, () -> mock(WhatsAppLoginService.class))
                .withUserConfiguration(NotificationModule.class, FeedRecipients.class, FeedPostAlerts.class,
                        WhatsAppLoginMessages.class)
                .run(app -> {
                    assertThat(app).hasNotFailed();
                    assertThat(app).hasSingleBean(NotificationService.class).hasSingleBean(FeedPostAlerts.class)
                            .hasSingleBean(IncomingMessages.class);
                });
    }
}
