package com.mycity.runwal.complaint.domain.model.complaint;

import com.mycity.runwal.complaint.domain.exception.InvalidComplaintException;
import com.mycity.runwal.shared.ddd.annotation.ValueObject;
import java.time.Duration;
import java.time.Instant;
import java.util.Objects;

/**
 * What the resident thought of the work: 1 (very poor) to 5 (excellent) stars, and a few words if they like.
 *
 * @param comment null when they gave none
 * @param ratedAt when they first rated it; changing their mind does not move it
 */
@ValueObject
public record ComplaintRating(int stars, String comment, Instant ratedAt) {

    public static final int MAX_COMMENT_LENGTH = 500;
    public static final Duration CHANGEABLE_FOR = Duration.ofDays(7);

    public ComplaintRating {
        Objects.requireNonNull(ratedAt, "ratedAt");
        if (stars < 1 || stars > 5) {
            throw new InvalidComplaintException("A rating is 1 to 5 stars");
        }
        comment = comment == null || comment.isBlank() ? null : comment.strip();
        if (comment != null && comment.length() > MAX_COMMENT_LENGTH) {
            throw new InvalidComplaintException(
                    "A rating comment can have at most " + MAX_COMMENT_LENGTH + " characters");
        }
    }

    boolean changeableAt(Instant now) {
        return !now.isAfter(ratedAt.plus(CHANGEABLE_FOR));
    }
}
