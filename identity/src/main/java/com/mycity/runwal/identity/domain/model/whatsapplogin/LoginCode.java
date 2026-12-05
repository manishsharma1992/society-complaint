package com.mycity.runwal.identity.domain.model.whatsapplogin;

import com.mycity.runwal.identity.domain.exception.InvalidIdentityException;
import com.mycity.runwal.shared.ddd.annotation.ValueObject;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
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

    /** Always at least one digit and one letter, so ordinary words never look like a code. */
    public static LoginCode generate(RandomGenerator random) {
        while (true) {
            StringBuilder code = new StringBuilder();
            for (int i = 0; i < LENGTH; i++) {
                code.append(ALPHABET.charAt(random.nextInt(ALPHABET.length())));
            }
            String value = code.toString();
            if (hasDigit(value) && value.chars().anyMatch(Character::isLetter)) {
                return new LoginCode(value);
            }
        }
    }

    /**
     * Every code-shaped token with a digit in a message, ignoring case, with or without the hyphen or a space in the
     * middle; candidates may overlap ("wxyz K7P2-9XQM"), so the caller tries each against its pending logins.
     */
    public static List<LoginCode> findAllIn(String text) {
        List<LoginCode> found = new ArrayList<>();
        if (text == null) {
            return found;
        }
        Matcher matcher = IN_TEXT.matcher(text.toUpperCase(Locale.ROOT));
        for (int from = 0; from < text.length() && matcher.find(from); from = matcher.start() + 1) {
            String value = matcher.group(1) + matcher.group(2);
            if (hasDigit(value)) {
                found.add(new LoginCode(value));
            }
        }
        return found;
    }

    private static boolean hasDigit(String value) {
        return value.chars().anyMatch(Character::isDigit);
    }

    /** "K7P2-9XQM". */
    public String display() {
        return value.substring(0, 4) + "-" + value.substring(4);
    }
}
