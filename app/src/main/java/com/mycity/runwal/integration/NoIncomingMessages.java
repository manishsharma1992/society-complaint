package com.mycity.runwal.integration;

import com.mycity.runwal.notification.application.port.IncomingMessages;
import java.util.Optional;
import org.springframework.stereotype.Component;

/** Seva does not log in by WhatsApp message, so it answers nothing that people send to its number. */
@Component
class NoIncomingMessages implements IncomingMessages {

    @Override
    public Optional<String> replyTo(String fromDigits, String text) {
        return Optional.empty();
    }
}
