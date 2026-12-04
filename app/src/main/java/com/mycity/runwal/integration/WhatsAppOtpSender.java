package com.mycity.runwal.integration;

import com.mycity.runwal.identity.application.port.OtpSender;
import com.mycity.runwal.identity.domain.model.user.PhoneNumber;
import com.mycity.runwal.notification.application.service.NotificationService;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Component;

/**
 * Login codes by WhatsApp, in place of the server log, once Meta has verified the business and approved the
 * login_code template (notification.whatsapp.login-codes=true).
 */
@Component
@Primary
@ConditionalOnProperty(name = "notification.whatsapp.login-codes", havingValue = "true")
class WhatsAppOtpSender implements OtpSender {

    private final NotificationService notifications;

    WhatsAppOtpSender(NotificationService notifications) {
        this.notifications = notifications;
    }

    @Override
    public void send(PhoneNumber phone, String code) {
        notifications.sendLoginCode(phone.value(), code);
    }
}
