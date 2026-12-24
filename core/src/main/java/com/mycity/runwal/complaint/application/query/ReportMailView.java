package com.mycity.runwal.complaint.application.query;

import java.time.YearMonth;

/** The monthly email to a tower's committee. */
public record ReportMailView(String to, YearMonth month, TowerReportsView reports) {
}
