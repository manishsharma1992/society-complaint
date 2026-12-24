package com.mycity.runwal.complaint.application.port;

import com.mycity.runwal.complaint.application.query.PrintedAttendanceView;

/** Turns the attendance of a tower's staff into a PDF file. */
public interface AttendancePrinter {

    byte[] print(PrintedAttendanceView attendance);
}
