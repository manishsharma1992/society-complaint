package com.mycity.runwal.complaint.domain.event;

import com.mycity.runwal.complaint.domain.model.complaint.ComplaintId;
import com.mycity.runwal.shared.ddd.DomainEvent;
import com.mycity.runwal.shared.id.SocietyId;
import com.mycity.runwal.shared.id.UserId;
import java.time.Instant;

/** @param assignedBy null when the system assigned it automatically */
public record ComplaintAssigned(ComplaintId complaintId, SocietyId societyId, UserId assignee, UserId assignedBy, Instant occurredOn) implements DomainEvent {
}
