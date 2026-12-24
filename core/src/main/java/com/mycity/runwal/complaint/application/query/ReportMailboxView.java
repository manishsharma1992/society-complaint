package com.mycity.runwal.complaint.application.query;

/** Where a tower's monthly report goes; for the society admin only. */
public record ReportMailboxView(long societyId, long towerId, String email) {
}
