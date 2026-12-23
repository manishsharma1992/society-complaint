package com.mycity.runwal.complaint.domain.model.complaint;

import com.mycity.runwal.shared.ddd.annotation.ValueObject;
import java.time.Instant;
import java.util.Objects;

/** An estimate and when it was given. It informs the resident; the SLA deadline (dueAt) does not move. */
@ValueObject
public record GivenEstimate(ResolutionEstimate estimate, Instant givenAt) {

    public GivenEstimate {
        Objects.requireNonNull(estimate, "estimate");
        Objects.requireNonNull(givenAt, "givenAt");
    }

    public Instant expectedBy() {
        return givenAt.plus(estimate.duration());
    }
}
