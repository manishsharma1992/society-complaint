package com.mycity.runwal.complaint.application.command;

import java.time.YearMonth;

/** @param email the tower committee's mailbox; never logged */
public record SendMonthlyReportCommand(long societyId, long towerId, YearMonth month, String email) {
}
