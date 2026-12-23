package com.mycity.runwal.complaint.domain.event;

import com.mycity.runwal.complaint.domain.model.complaint.ComplaintId;
import com.mycity.runwal.shared.ddd.DomainEvent;
import com.mycity.runwal.shared.id.SocietyId;
import com.mycity.runwal.shared.id.TowerId;
import com.mycity.runwal.shared.id.UserId;
import java.time.Instant;

/**
 * Nobody was assigned, or the assignee did not say how long it will take, within the time allowed.
 *
 * @param towerId  null for a society-wide area
 * @param assignee null while nobody is assigned
 */
public record ComplaintLeftUnattended(ComplaintId complaintId, SocietyId societyId, TowerId towerId, UserId assignee,
                                   Instant occurredOn) implements DomainEvent {
}
