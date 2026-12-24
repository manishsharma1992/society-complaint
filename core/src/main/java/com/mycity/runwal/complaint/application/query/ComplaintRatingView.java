package com.mycity.runwal.complaint.application.query;

import java.time.Instant;

/**
 * The rating of one complaint, for whoever may see it.
 *
 * @param stars   1 to 5, or null when it has not been rated
 * @param mayRate the caller may give a rating, or still change theirs
 */
public record ComplaintRatingView(Integer stars, String comment, Instant ratedAt, boolean mayRate) {
}
