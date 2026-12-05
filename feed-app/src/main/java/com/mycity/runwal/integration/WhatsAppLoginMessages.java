package com.mycity.runwal.integration;

import com.mycity.runwal.identity.application.service.WhatsAppLoginService;
import com.mycity.runwal.notification.application.port.IncomingMessages;
import java.util.Optional;
import org.springframework.stereotype.Component;

/** Notification's IncomingMessages port, answered by Identity: a message carrying a login code confirms that login. */
@Component
class WhatsAppLoginMessages implements IncomingMessages {

    private final WhatsAppLoginService login;

    WhatsAppLoginMessages(WhatsAppLoginService login) {
        this.login = login;
    }

    @Override
    public Optional<String> replyTo(String fromDigits, String text) {
        return login.confirm(fromDigits, text);
    }
}
