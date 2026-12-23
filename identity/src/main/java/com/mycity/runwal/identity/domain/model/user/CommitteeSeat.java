package com.mycity.runwal.identity.domain.model.user;

import com.mycity.runwal.shared.ddd.annotation.ValueObject;
import com.mycity.runwal.shared.id.SocietyId;
import java.util.Objects;

/** A resident's place on a society's committee. */
@ValueObject
public record CommitteeSeat(SocietyId societyId, CommitteeTitle title) {

    public CommitteeSeat {
        Objects.requireNonNull(societyId, "societyId");
        Objects.requireNonNull(title, "title");
    }
}
