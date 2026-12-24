package com.mycity.runwal.complaint.application.port;

import com.mycity.runwal.complaint.application.query.PrintedStaffReportView;

/** Turns the staff report into a PDF file. */
public interface StaffReportPrinter {

    byte[] print(PrintedStaffReportView report);
}
