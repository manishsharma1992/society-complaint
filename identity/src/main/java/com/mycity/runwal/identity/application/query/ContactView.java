package com.mycity.runwal.identity.application.query;

import com.mycity.runwal.identity.domain.model.user.AppUser;

/**
 * How to reach a user, for other contexts in the same process only (never over REST: it holds the phone number).
 *
 * @param phone           e.g. +919876543210
 * @param name            null until the user registers
 * @param whatsappUpdates the user agreed to WhatsApp updates
 * @param language        en, hi or mr
 */
public record ContactView(String phone, String name, boolean whatsappUpdates, String language) {

    public static ContactView of(AppUser user) {
        return new ContactView(user.phone().value(), user.name().orElse(null),
                user.whatsappUpdatesSince().isPresent(), user.language().code());
    }
}
