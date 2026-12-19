package com.mycity.runwal.identity.application.service;

import com.mycity.runwal.identity.application.port.CurrentUser;
import com.mycity.runwal.identity.domain.model.user.AppUser;
import com.mycity.runwal.identity.domain.model.user.AppUserRepository;
import com.mycity.runwal.identity.domain.model.user.Role;
import com.mycity.runwal.identity.domain.model.user.UserStatus;
import com.mycity.runwal.shared.id.SocietyId;

/**
 * Only an active society admin grants roles; sign-ups are also reviewed by the platform owner. Checked against the
 * stored user, not the token, so taking the role away takes effect immediately.
 */
final class SocietyAdminCheck {

    private final AppUserRepository users;
    private final CurrentUser currentUser;

    SocietyAdminCheck(AppUserRepository users, CurrentUser currentUser) {
        this.users = users;
        this.currentUser = currentUser;
    }

    AppUser require(SocietyId societyId, String action) {
        return users.findById(currentUser.userId())
                .filter(user -> user.status() == UserStatus.ACTIVE && user.hasRoleIn(Role.SOCIETY_ADMIN, societyId))
                .orElseThrow(() -> new ActionNotAllowedException("Only the society admin can " + action));
    }

    AppUser requireReviewer(SocietyId societyId, String action) {
        return users.findById(currentUser.userId())
                .filter(user -> reviewsSignUps(user, societyId))
                .orElseThrow(() -> new ActionNotAllowedException(
                        "Only the society admin or the platform owner can " + action));
    }

    static boolean reviewsSignUps(AppUser user, SocietyId societyId) {
        return user.status() == UserStatus.ACTIVE
                && (user.isPlatformOwner() || user.hasRoleIn(Role.SOCIETY_ADMIN, societyId));
    }

    AppUser requirePlatformOwner(String action) {
        return users.findById(currentUser.userId())
                .filter(user -> user.status() == UserStatus.ACTIVE && user.isPlatformOwner())
                .orElseThrow(() -> new ActionNotAllowedException("Only the platform owner can " + action));
    }
}
