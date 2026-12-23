package com.mycity.runwal.identity.application.query;

import com.mycity.runwal.shared.id.SocietyId;
import com.mycity.runwal.identity.domain.model.user.AppUser;

/**
 * Only what other people may see of a user: no phone number (India DPDP Act).
 *
 * @param committeeTitle their place on this society's committee; null for most people
 */
public record UserNameView(long id, String name, String committeeTitle) {

    public static UserNameView of(AppUser user, SocietyId societyId) {
        return new UserNameView(user.id().value(), user.name().orElse("User " + user.id().value()),
                user.committeeTitleIn(societyId).map(Enum::name).orElse(null));
    }
}
