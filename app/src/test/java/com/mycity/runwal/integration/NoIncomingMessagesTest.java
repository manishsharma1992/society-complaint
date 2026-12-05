package com.mycity.runwal.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import com.mycity.runwal.identity.application.service.UserDirectoryService;
import com.mycity.runwal.notification.application.port.IncomingMessages;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;

class NoIncomingMessagesTest {

    @Test
    void sevaAnswersNothing() {
        assertThat(new NoIncomingMessages().replyTo("919876543210", "Log me in: ABCD-2345")).isEmpty();
    }

    /** The notification module, as the app's scan finds it. */
    @Configuration
    @ComponentScan("com.mycity.runwal.notification")
    static class NotificationModule {
    }

    @Test
    void sevaHasEverythingTheNotificationModuleNeeds() {
        new ApplicationContextRunner()
                .withBean(UserDirectoryService.class, () -> mock(UserDirectoryService.class))
                .withUserConfiguration(NotificationModule.class, IdentityRecipients.class, NoIncomingMessages.class)
                .run(app -> {
                    assertThat(app).hasNotFailed();
                    assertThat(app).hasSingleBean(IncomingMessages.class);
                });
    }
}
