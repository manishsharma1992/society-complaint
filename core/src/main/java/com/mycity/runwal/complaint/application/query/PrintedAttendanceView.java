package com.mycity.runwal.complaint.application.query;

import java.time.LocalDate;
import java.util.List;

/** Everything the printed attendance of a tower's staff says. Days are inclusive. */
public record PrintedAttendanceView(String society, String tower, LocalDate firstDay, LocalDate lastDay,
                                    LocalDate madeOn, String madeBy, List<PersonView> people) {

    /**
     * @param daysPresent days on which they started a shift that is not disputed
     * @param minutes     the same time as in the staff report
     */
    public record PersonView(String name, String trade, List<ShiftWorkedView> shifts, int daysPresent, long minutes) {
    }
}
