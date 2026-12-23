package com.mycity.runwal.identity.application.command;

/** @param title CHAIRMAN, SECRETARY, TREASURER or COMMITTEE_MEMBER; null takes the label away */
public record SetCommitteeTitleCommand(long societyId, long userId, String title) {
}
