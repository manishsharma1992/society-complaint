package com.mycity.runwal.identity.domain.model.whatsapplogin;

import com.mycity.runwal.identity.domain.exception.InvalidIdentityException;
import com.mycity.runwal.identity.domain.model.user.Language;
import com.mycity.runwal.identity.domain.model.user.PhoneNumber;
import com.mycity.runwal.shared.ddd.annotation.AggregateRoot;
import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;

/**
 * A browser asked to log in by sending {@code code} on WhatsApp. It is confirmed once, by the first message that
 * carries the code, and then collected by the browser that asked ({@code requestId} is known only to that browser).
 */
@AggregateRoot
public class WhatsAppLogin {

    public static final Duration VALIDITY = Duration.ofMinutes(5);

    private final String requestId;
    private final LoginCode code;
    private final Language language;
    private final String address;
    private final Instant expiresAt;
    private PhoneNumber confirmedBy;

    private WhatsAppLogin(String requestId, LoginCode code, Language language, String address, Instant expiresAt) {
        this.requestId = Objects.requireNonNull(requestId, "requestId");
        this.code = Objects.requireNonNull(code, "code");
        this.language = Objects.requireNonNull(language, "language");
        this.address = Objects.requireNonNull(address, "address");
        this.expiresAt = Objects.requireNonNull(expiresAt, "expiresAt");
    }

    public static WhatsAppLogin request(String requestId, LoginCode code, Language language, String address,
                                        Instant now) {
        return new WhatsAppLogin(requestId, code, language, address, now.plus(VALIDITY));
    }

    public void confirm(PhoneNumber phone, Instant now) {
        if (!isPending(now)) {
            throw new InvalidIdentityException("That login code has expired or was already used");
        }
        this.confirmedBy = Objects.requireNonNull(phone, "phone");
    }

    public boolean isExpired(Instant now) {
        return !now.isBefore(expiresAt);
    }

    /** Waiting for its message: not expired and not confirmed yet. */
    public boolean isPending(Instant now) {
        return !isExpired(now) && confirmedBy == null;
    }

    public String requestId() {
        return requestId;
    }

    public LoginCode code() {
        return code;
    }

    public Language language() {
        return language;
    }

    public String address() {
        return address;
    }

    public Instant expiresAt() {
        return expiresAt;
    }

    public Optional<PhoneNumber> confirmedBy() {
        return Optional.ofNullable(confirmedBy);
    }
}
