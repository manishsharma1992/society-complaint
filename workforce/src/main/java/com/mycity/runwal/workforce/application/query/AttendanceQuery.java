package com.mycity.runwal.workforce.application.query;

import java.time.Instant;

/** Every shift of the society in [from, to), for a report. */
public record AttendanceQuery(long societyId, Instant from, Instant to) {
}
