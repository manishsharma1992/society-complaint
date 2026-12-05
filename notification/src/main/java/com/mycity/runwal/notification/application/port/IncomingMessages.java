package com.mycity.runwal.notification.application.port;

import java.util.Optional;

/** Answered by the apps: what to reply, if anything, to a WhatsApp text someone sent to our number. */
public interface IncomingMessages {

    /** @param fromDigits the sender's number, digits only with country code (as Meta sends it) */
    Optional<String> replyTo(String fromDigits, String text);
}
