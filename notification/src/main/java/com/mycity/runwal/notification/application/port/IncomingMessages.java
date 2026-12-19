package com.mycity.runwal.notification.application.port;

import com.mycity.runwal.notification.domain.model.notice.Reply;
import java.util.Optional;

/** Answered by the apps: what to reply, if anything, to a WhatsApp text someone sent to our number. */
public interface IncomingMessages {

    /** @param fromDigits the sender's number, digits only with country code (as Meta sends it) */
    Optional<String> replyTo(String fromDigits, String text);

    /**
     * Someone tapped one of our buttons. Apps that send none need not answer.
     *
     * @param value the tapped button's value; check it, as it may be old or not ours
     */
    default Optional<Reply> replyToTap(String fromDigits, String value) {
        return Optional.empty();
    }
}
