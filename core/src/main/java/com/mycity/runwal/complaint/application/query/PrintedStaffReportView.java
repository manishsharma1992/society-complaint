package com.mycity.runwal.complaint.application.query;

import java.time.LocalDate;
import java.util.List;

/**
 * Everything the printed staff report says. Days are inclusive.
 *
 * @param tower    null for the whole society
 * @param language en, hi or mr
 * @param parts    the days, weeks or months the period is broken into; empty for a single day
 */
public record PrintedStaffReportView(String society, String tower, LocalDate firstDay, LocalDate lastDay,
                                  LocalDate madeOn, String madeBy, String language, List<PartView> parts,
                                  List<RowView> rows) {

    public record PartView(LocalDate firstDay, LocalDate lastDay) {
    }

    /** One staff member; {@code perPart} has one entry for each of the report's parts. */
    public record RowView(String name, String trade, HoursWorkedView hours, StaffPerformanceView performance,
                      List<PartResultView> perPart) {
    }

    public record PartResultView(long minutes, int resolved) {
    }
}
