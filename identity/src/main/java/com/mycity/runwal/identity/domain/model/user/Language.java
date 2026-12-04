package com.mycity.runwal.identity.domain.model.user;

import com.mycity.runwal.identity.domain.exception.InvalidIdentityException;
import java.util.Arrays;
import java.util.Locale;

/** The language a user reads their WhatsApp messages in: the app's three languages. */
public enum Language {
    EN, HI, MR;

    /** The lowercase code the web app and WhatsApp templates use, e.g. "mr". */
    public String code() {
        return name().toLowerCase(Locale.ROOT);
    }

    public static Language from(String code) {
        return Arrays.stream(values())
                .filter(language -> language.code().equals(code))
                .findFirst()
                .orElseThrow(() -> new InvalidIdentityException("Unknown language '" + code + "'; expected en, hi or mr"));
    }
}
