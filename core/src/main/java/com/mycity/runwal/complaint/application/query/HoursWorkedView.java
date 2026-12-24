package com.mycity.runwal.complaint.application.query;

/** Time on shift in a period. */
public record HoursWorkedView(int shifts, long minutes) {

    public static final HoursWorkedView NONE = new HoursWorkedView(0, 0);
}
