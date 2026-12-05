package com.mycity.runwal.notification.infrastructure.config;

import com.mycity.runwal.notification.application.port.IncomingMessages;
import com.mycity.runwal.notification.application.port.Recipients;
import com.mycity.runwal.notification.application.port.WebhookSignature;
import com.mycity.runwal.notification.application.port.WhatsApp;
import com.mycity.runwal.notification.application.service.IncomingMessageService;
import com.mycity.runwal.notification.application.service.NotificationService;
import com.mycity.runwal.notification.application.service.SeenMessages;
import com.mycity.runwal.notification.infrastructure.client.CloudApiWhatsAppClient;
import com.mycity.runwal.notification.infrastructure.messaging.LogOnlyWhatsApp;
import com.mycity.runwal.notification.infrastructure.security.HmacWebhookSignature;
import java.time.Clock;
import java.time.Duration;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** WhatsApp through Meta's Cloud API when a token is configured; otherwise messages are only logged. */
@Configuration
class NotificationConfig {

    @Bean
    WhatsApp whatsApp(@Value("${notification.whatsapp.access-token:}") String accessToken,
                      @Value("${notification.whatsapp.phone-number-id:}") String phoneNumberId) {
        return accessToken.isBlank() || phoneNumberId.isBlank()
                ? new LogOnlyWhatsApp()
                : new CloudApiWhatsAppClient(phoneNumberId, accessToken);
    }

    @Bean
    WebhookSignature webhookSignature(@Value("${notification.whatsapp.app-secret:}") String appSecret) {
        return new HmacWebhookSignature(appSecret);
    }

    @Bean
    IncomingMessageService incomingMessageService(IncomingMessages incomingMessages, WhatsApp whatsApp) {
        return new IncomingMessageService(incomingMessages, whatsApp);
    }

    @Bean
    SeenMessages seenMessages() {
        return new SeenMessages(Clock.systemUTC(), Duration.ofMinutes(10), 10_000);
    }

    @Bean
    NotificationService notificationService(Recipients recipients, WhatsApp whatsApp,
                                            @Value("${notification.whatsapp.alert-phones:}") String alertPhones) {
        return new NotificationService(recipients, whatsApp, List.of(alertPhones.split(",")));
    }
}
