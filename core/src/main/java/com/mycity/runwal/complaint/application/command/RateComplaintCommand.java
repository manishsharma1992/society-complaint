package com.mycity.runwal.complaint.application.command;

/** @param comment optional */
public record RateComplaintCommand(long societyId, long complaintId, int stars, String comment) {
}
