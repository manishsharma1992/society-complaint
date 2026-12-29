package com.mycity.runwal.identity.domain.event;

import com.mycity.runwal.shared.ddd.DomainEvent;
import com.mycity.runwal.shared.id.SocietyId;
import com.mycity.runwal.shared.id.TowerId;
import com.mycity.runwal.shared.id.UserId;
import java.time.Instant;
import java.util.Set;

/** @param towers where the staff member works from now on; empty means all towers */
public record StaffTowersChanged(UserId staffId, SocietyId societyId, Set<TowerId> towers, UserId changedBy,
                                 Instant occurredOn) implements DomainEvent {
}
