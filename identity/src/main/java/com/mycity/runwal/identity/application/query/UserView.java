package com.mycity.runwal.identity.application.query;

import com.mycity.runwal.identity.domain.model.user.AppUser;
import java.util.List;

/**
 * Read model of a user, in plain types so the interfaces layer never sees the domain.
 *
 * @param name  null until the user registers
 * @param claim the flat the user registered for, or null
 * @param platformOwner runs the platform: decides which add-ons each society may use
 * @param whatsappUpdates the user agreed to WhatsApp updates
 * @param language the language of their WhatsApp messages: en, hi or mr
 */
public record UserView(long id, String phone, String name, String status, List<RoleView> roles, FlatClaimView claim,
                       String rejectionReason, boolean platformOwner, boolean whatsappUpdates,
                       String language) {

    public static UserView of(AppUser user) {
        return new UserView(user.id().value(), user.phone().value(), user.name().orElse(null), user.status().name(),
                user.roles().stream().map(RoleView::of).toList(),
                user.claim().map(FlatClaimView::of).orElse(null), user.rejectionReason().orElse(null),
                user.isPlatformOwner(), user.whatsappUpdatesSince().isPresent(), user.language().code());
    }
}
