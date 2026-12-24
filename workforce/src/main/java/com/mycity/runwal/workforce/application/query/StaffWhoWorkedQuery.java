package com.mycity.runwal.workforce.application.query;

import java.time.Instant;

/**
 * Who had a shift in [from, to), for a report.
 *
 * @param towerId only those who worked for this tower at the time; null for the whole society
 */
public record StaffWhoWorkedQuery(long societyId, Long towerId, Instant from, Instant to) {
}
