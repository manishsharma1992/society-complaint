package com.mycity.runwal.identity.domain.model.user;

import com.mycity.runwal.shared.ddd.annotation.ValueObject;
import com.mycity.runwal.shared.id.SocietyId;
import java.util.Objects;

/** A staff member's trade in the society they work for. */
@ValueObject
public record StaffTrade(SocietyId societyId, Trade trade) {

    public StaffTrade {
        Objects.requireNonNull(societyId, "societyId");
        Objects.requireNonNull(trade, "trade");
    }
}
