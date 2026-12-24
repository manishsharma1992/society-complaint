package com.mycity.runwal.complaint.application.command;

/** @param email where the tower's monthly report goes; blank for no email */
public record SetReportMailboxCommand(long societyId, long towerId, String email) {
}
