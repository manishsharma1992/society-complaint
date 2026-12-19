package com.mycity.runwal.notification.domain.model.notice;

import com.mycity.runwal.shared.ddd.annotation.ValueObject;
import java.util.Objects;

/**
 * A button under a message; tapping it sends its value back to us.
 *
 * @param value what comes back, never shown
 * @param title what the person sees, at most 20 characters (WhatsApp's limit)
 */
@ValueObject
public record ReplyButton(String value, String title) {

    public ReplyButton {
        Objects.requireNonNull(value, "value");
        Objects.requireNonNull(title, "title");
    }
}
