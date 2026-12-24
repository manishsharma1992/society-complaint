package com.mycity.runwal.complaint.domain.model.complaint;

import com.mycity.runwal.shared.ddd.annotation.ValueObject;
import com.mycity.runwal.shared.id.UserId;
import java.util.Objects;

/** The average of the stars residents gave for one staff member's work. */
@ValueObject
public record StaffRating(UserId staff, double averageStars, int ratings) {

    /** With fewer, one angry resident would define someone, and staff could tell who rated them. */
    public static final int MIN_RATINGS_TO_SHOW = 5;

    public StaffRating {
        Objects.requireNonNull(staff, "staff");
    }

    public boolean mayBeShown() {
        return ratings >= MIN_RATINGS_TO_SHOW;
    }
}
