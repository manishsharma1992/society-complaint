package com.mycity.runwal.complaint.domain.event;

import com.mycity.runwal.complaint.domain.model.complaint.ComplaintId;
import com.mycity.runwal.complaint.domain.model.complaint.ResolutionEstimate;
import com.mycity.runwal.shared.ddd.DomainEvent;
import com.mycity.runwal.shared.id.SocietyId;
import com.mycity.runwal.shared.id.UserId;
import java.time.Instant;

public record ComplaintEstimateGiven(ComplaintId complaintId, SocietyId societyId, ResolutionEstimate estimate,
                                     UserId givenBy, Instant occurredOn) implements DomainEvent {
}
