package com.mycity.runwal.identity.application.query;

import com.mycity.runwal.identity.domain.model.user.AppUser;
import com.mycity.runwal.shared.id.SocietyId;
import com.mycity.runwal.shared.id.TowerId;
import java.util.List;

/** @param towerIds the towers this staff member works in; empty means all towers */
public record StaffTowersView(UserNameView user, List<Long> towerIds) {

    public static StaffTowersView of(AppUser user, SocietyId societyId) {
        return new StaffTowersView(UserNameView.of(user, societyId),
                user.staffTowersIn(societyId).stream().map(TowerId::value).sorted().toList());
    }
}
