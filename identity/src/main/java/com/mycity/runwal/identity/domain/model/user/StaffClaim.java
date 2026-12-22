package com.mycity.runwal.identity.domain.model.user;

import com.mycity.runwal.shared.ddd.annotation.ValueObject;
import com.mycity.runwal.shared.id.SocietyId;
import java.util.Objects;

/** A person says they work for the society; the reviewer recognises them and picks their towers on approval. */
@ValueObject
public record StaffClaim(SocietyId societyId) implements SignUpClaim {

    public StaffClaim {
        Objects.requireNonNull(societyId, "societyId");
    }
}
