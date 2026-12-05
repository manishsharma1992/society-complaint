package com.mycity.runwal.identity.domain.model.whatsapplogin;

import com.mycity.runwal.identity.domain.exception.InvalidIdentityException;
import com.mycity.runwal.shared.ddd.annotation.ValueObject;
import java.util.Locale;
import java.util.Optional;
import java.util.random.RandomGenerator;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** The short code a person sends on WhatsApp to log in: 8 characters without look-alikes, shown as "XXXX-XXXX". */
@ValueObject
public record LoginCode(String value) {

    public static final String ALPHABET = "ABCDEFGHJKMNPQRSTUVWXYZ23456789";
    private static final int LENGTH = 8;
    private static final Pattern IN_TEXT = Pattern.compile(
            "(?<![A-Z0-9])([" + ALPHABET + "]{4})[- ]?([" + ALPHABET + "]{4})(?![A-Z0-9])");

    public LoginCode {
        if (value == null || value.length() != LENGTH || !value.chars().allMatch(c -> ALPHABET.indexOf(c) >= 0)) {
            throw new InvalidIdentityException("Not a valid login code");
        }
    }

    public static LoginCode generate(RandomGenerator random) {
        StringBuilder code = new StringBuilder();
        for (int i = 0; i < LENGTH; i++) {
            code.append(ALPHABET.charAt(random.nextInt(ALPHABET.length())));
        }
        return new LoginCode(code.toString());
    }

    /** The first code in a message, ignoring case, with or without the hyphen or a space in the middle. */
    public static Optional<LoginCode> findIn(String text) {
        if (text == null) {
            return Optional.empty();
        }
        Matcher matcher = IN_TEXT.matcher(text.toUpperCase(Locale.ROOT));
        return matcher.find() ? Optional.of(new LoginCode(matcher.group(1) + matcher.group(2))) : Optional.empty();
    }

    /** "K7P2-9XQM". */
    public String display() {
        return value.substring(0, 4) + "-" + value.substring(4);
    }
}
