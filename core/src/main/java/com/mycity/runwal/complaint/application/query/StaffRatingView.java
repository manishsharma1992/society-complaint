package com.mycity.runwal.complaint.application.query;

/** The average stars one staff member got, and from how many ratings. */
public record StaffRatingView(long staffId, double averageStars, int ratings) {
}
