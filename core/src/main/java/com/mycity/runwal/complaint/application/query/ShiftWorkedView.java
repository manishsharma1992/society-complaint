package com.mycity.runwal.complaint.application.query;

import com.mycity.runwal.shared.id.UserId;
import java.time.Instant;

/**
 * @param endedAt null while the staff member has not clocked out
 * @param minutes what counts inside the period; 0 when disputed
 * @param review  CONFIRMED, DISPUTED or NOT_REVIEWED
 */
public record ShiftWorkedView(UserId staffId, Instant startedAt, Instant endedAt, long minutes, String review) {
}
