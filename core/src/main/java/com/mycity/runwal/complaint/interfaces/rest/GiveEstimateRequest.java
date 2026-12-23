package com.mycity.runwal.complaint.interfaces.rest;

import jakarta.validation.constraints.NotBlank;

/** @param estimate THIRTY_MINUTES, ONE_HOUR, FIVE_HOURS or ONE_DAY */
record GiveEstimateRequest(@NotBlank String estimate) {
}
