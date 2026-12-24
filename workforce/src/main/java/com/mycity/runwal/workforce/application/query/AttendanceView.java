package com.mycity.runwal.workforce.application.query;

import java.time.Instant;

/**
 * One shift on an attendance report: no selfies, no locations.
 *
 * @param endedAt        null while the staff member has not clocked out
 * @param minutesCounted time on duty inside the period; 0 when disputed
 * @param review         CONFIRMED, DISPUTED or NOT_REVIEWED
 */
public record AttendanceView(long staffId, Instant startedAt, Instant endedAt, long minutesCounted, String review) {
}
