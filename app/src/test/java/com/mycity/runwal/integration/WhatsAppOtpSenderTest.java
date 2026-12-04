package com.mycity.runwal.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import com.mycity.runwal.identity.application.port.OtpSender;
import com.mycity.runwal.identity.domain.model.user.PhoneNumber;
import com.mycity.runwal.notification.application.service.NotificationService;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

class WhatsAppOtpSenderTest {

    private static final OtpSender LOG = (phone, code) -> { };
    private final NotificationService notifications = mock(NotificationService.class);

    private final ApplicationContextRunner context = new ApplicationContextRunner()
            .withBean("otpSender", OtpSender.class, () -> LOG)
            .withBean(NotificationService.class, () -> notifications)
            .withUserConfiguration(WhatsAppOtpSender.class);

    @Test
    void codesStayInTheLogUntilWhatsAppLoginCodesAreSwitchedOn() {
        context.run(app -> assertThat(app.getBean(OtpSender.class)).isSameAs(LOG));
    }

    @Test
    void switchedOnCodesGoByWhatsApp() {
        context.withPropertyValues("notification.whatsapp.login-codes=true").run(app -> {
            app.getBean(OtpSender.class).send(PhoneNumber.parse("9876543210"), "123456");
            verify(notifications).sendLoginCode("+919876543210", "123456");
        });
    }
}
