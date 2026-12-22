package com.mycity.runwal.integration;

import java.util.Locale;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** What a button about one sign-up sends back, e.g. "signup:ask:1:100:667" (society, user, flat; 0: staff). */
record SignUpButton(Step step, long societyId, long userId, long flatId) {

    enum Step { ASK, YES, NO }

    // at most 18 digits, so every number fits a long
    private static final Pattern VALUE = Pattern.compile("signup:(ask|yes|no):(\\d{1,18}):(\\d{1,18}):(\\d{1,18})");

    static Optional<SignUpButton> parse(String value) {
        Matcher m = VALUE.matcher(value);
        return m.matches()
                ? Optional.of(new SignUpButton(Step.valueOf(m.group(1).toUpperCase(Locale.ROOT)),
                        Long.parseLong(m.group(2)), Long.parseLong(m.group(3)), Long.parseLong(m.group(4))))
                : Optional.empty();
    }

    /** Flat ids start at 1, so 0 marks a staff sign-up. */
    static final long STAFF = 0;

    boolean staff() {
        return flatId == STAFF;
    }

    SignUpButton with(Step next) {
        return new SignUpButton(next, societyId, userId, flatId);
    }

    String value() {
        return "signup:" + step.name().toLowerCase(Locale.ROOT) + ":" + societyId + ":" + userId + ":" + flatId;
    }
}
