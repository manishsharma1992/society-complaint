package com.mycity.runwal.identity.domain.model.user;

import com.mycity.runwal.shared.id.SocietyId;

/** What a person says they are when signing up: a resident of a flat, or staff of the society. */
public sealed interface SignUpClaim permits FlatClaim, StaffClaim {

    SocietyId societyId();
}
