package com.mycity.runwal.complaint.application.query;

import com.mycity.runwal.complaint.domain.model.complaint.ComplaintId;
import com.mycity.runwal.shared.id.SocietyId;
import java.time.Instant;

/** A complaint whose reminder has not gone out yet, and when it should. */
public record WaitingComplaintView(SocietyId societyId, ComplaintId complaintId, Instant reminderDueAt) {
}
