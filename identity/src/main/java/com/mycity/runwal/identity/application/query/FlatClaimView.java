package com.mycity.runwal.identity.application.query;

import com.mycity.runwal.identity.domain.model.user.FlatClaim;
import com.mycity.runwal.identity.domain.model.user.SignUpClaim;

/** A sign-up's claim: a flat with OWNER or TENANT, or occupancy STAFF and no flat. */
public record FlatClaimView(long societyId, Long flatId, String occupancy) {

    static FlatClaimView of(SignUpClaim claim) {
        return claim instanceof FlatClaim flat
                ? new FlatClaimView(flat.societyId().value(), flat.flatId().value(), flat.occupancy().name())
                : new FlatClaimView(claim.societyId().value(), null, "STAFF");
    }
}
