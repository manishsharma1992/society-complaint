package com.mycity.runwal.notification.domain.model.notice;

import com.mycity.runwal.shared.ddd.annotation.ValueObject;
import java.util.Objects;

/**
 * A WhatsApp number to send to.
 *
 * @param phone    digits only with the country code, as WhatsApp wants it, e.g. 919876543210
 * @param language en, hi or mr
 */
@ValueObject
public record Recipient(String phone, String language) {

    public Recipient {
        Objects.requireNonNull(phone, "phone");
        Objects.requireNonNull(language, "language");
    }
}
