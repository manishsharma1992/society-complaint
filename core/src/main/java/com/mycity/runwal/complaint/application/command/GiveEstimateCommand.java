package com.mycity.runwal.complaint.application.command;

/** @param estimate THIRTY_MINUTES, ONE_HOUR, FIVE_HOURS or ONE_DAY */
public record GiveEstimateCommand(long societyId, long complaintId, String estimate) {
}
