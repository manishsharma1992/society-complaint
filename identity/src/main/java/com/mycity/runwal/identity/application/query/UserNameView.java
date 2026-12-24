package com.mycity.runwal.identity.application.query;

import com.mycity.runwal.identity.domain.model.user.Role;
import com.mycity.runwal.shared.id.SocietyId;
import com.mycity.runwal.identity.domain.model.user.AppUser;

/**
 * Only what other people may see of a user: no phone number (India DPDP Act).
 *
 * @param committeeTitle their place on this society's committee; null for most people
 * @param trade          what a staff member does; null for everyone else and staff without one
 */
public record UserNameView(long id, String name, String committeeTitle, String trade, boolean societyAdmin,
                           boolean towerAdmin) {

    public static UserNameView of(AppUser user, SocietyId societyId) {
        return new UserNameView(user.id().value(), user.name().orElse("User " + user.id().value()),
                user.committeeTitleIn(societyId).map(Enum::name).orElse(null),
                user.tradeIn(societyId).map(Enum::name).orElse(null), user.hasRoleIn(Role.SOCIETY_ADMIN, societyId),
                user.hasRoleIn(Role.TOWER_ADMIN, societyId));
    }
}
