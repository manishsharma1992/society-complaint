package com.mycity.runwal.complaint.domain.model.complaint;

import com.mycity.runwal.complaint.domain.exception.InvalidComplaintException;
import java.time.Duration;
import java.util.Arrays;

/** How long the person working on a complaint says it will take. */
public enum ResolutionEstimate {
    THIRTY_MINUTES(Duration.ofMinutes(30)),
    ONE_HOUR(Duration.ofHours(1)),
    FIVE_HOURS(Duration.ofHours(5)),
    ONE_DAY(Duration.ofDays(1));

    private final Duration duration;

    ResolutionEstimate(Duration duration) {
        this.duration = duration;
    }

    public Duration duration() {
        return duration;
    }

    public static ResolutionEstimate from(String name) {
        return Arrays.stream(values())
                .filter(estimate -> estimate.name().equals(name))
                .findFirst()
                .orElseThrow(() -> new InvalidComplaintException(
                        "Unknown estimate '" + name + "'; expected one of " + Arrays.toString(values())));
    }
}
