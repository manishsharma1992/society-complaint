package com.mycity.runwal.complaint.application.query;

/**
 * One staff member's row in the staff report. {@code assigned}, {@code started} and {@code rejected} count
 * complaints raised in the period and assigned to them, whatever is about resolving counts those resolved in the
 * period (also when raised earlier); the backlog ({@code openNow}, {@code overdueNow}) is everything assigned to them that is not done yet.
 *
 * @param medianMinutesToStart   from assignment to "work started", or null if nothing was started
 * @param medianMinutesToResolve from assignment to "resolved", or null if nothing was resolved
 * @param averageStars           what residents gave for the complaints resolved in the period; null without
 *                               ratings, or when there are too few to show it
 * @param ratings                how many of those they rated
 * @param resolvedWithinSla      resolved no later than the category's SLA deadline
 */
public record StaffPerformanceView(long staffId, int assigned, int started, int resolved, int rejected,
                                   Long medianMinutesToStart, Long medianMinutesToResolve, int resolvedWithinSla,
                                   int openNow, int overdueNow, Double averageStars, int ratings) {

    public static StaffPerformanceView nothing(long staffId) {
        return new StaffPerformanceView(staffId, 0, 0, 0, 0, null, null, 0, 0, 0, null, 0);
    }
}
