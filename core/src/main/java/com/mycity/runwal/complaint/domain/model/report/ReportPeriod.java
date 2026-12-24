package com.mycity.runwal.complaint.domain.model.report;

import com.mycity.runwal.complaint.domain.exception.InvalidComplaintException;
import com.mycity.runwal.shared.ddd.annotation.ValueObject;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.DayOfWeek;
import java.time.temporal.ChronoUnit;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.UnaryOperator;

/** The time a report covers, [from, to), in the societies' time zone. */
@ValueObject
public record ReportPeriod(Instant from, Instant to) {

    /** Every society is in India. */
    public static final ZoneId ZONE = ZoneId.of("Asia/Kolkata");
    private static final int DAILY_UP_TO = 7;
    private static final int WEEKLY_UP_TO = 62;

    public ReportPeriod {
        Objects.requireNonNull(from, "from");
        Objects.requireNonNull(to, "to");
        if (!to.isAfter(from)) {
            throw new InvalidComplaintException("The report period must end after it starts");
        }
    }

    public LocalDate firstDay() {
        return from.atZone(ZONE).toLocalDate();
    }

    public LocalDate lastDay() {
        return to.minusNanos(1).atZone(ZONE).toLocalDate();
    }

    public boolean contains(Instant moment) {
        return !moment.isBefore(from) && moment.isBefore(to);
    }

    /**
     * The pieces a reader compares: days up to a week, weeks (from Monday) up to two months, else calendar months.
     * The first and last piece are cut to the period; a single day has none.
     */
    public List<ReportPeriod> parts() {
        long days = ChronoUnit.DAYS.between(firstDay(), lastDay()) + 1;
        if (days == 1) {
            return List.of();
        }
        UnaryOperator<LocalDate> next = days <= DAILY_UP_TO ? day -> day.plusDays(1)
                : days <= WEEKLY_UP_TO ? day -> day.with(TemporalAdjusters.next(DayOfWeek.MONDAY))
                : day -> day.with(TemporalAdjusters.firstDayOfNextMonth());
        List<ReportPeriod> parts = new ArrayList<>();
        for (Instant start = from; start.isBefore(to); ) {
            Instant end = next.apply(start.atZone(ZONE).toLocalDate()).atStartOfDay(ZONE).toInstant();
            parts.add(new ReportPeriod(start, end.isBefore(to) ? end : to));
            start = end;
        }
        return parts;
    }
}
