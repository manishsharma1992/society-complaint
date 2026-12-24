package com.mycity.runwal.complaint.domain.model.report;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.mycity.runwal.complaint.domain.exception.InvalidComplaintException;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;

class ReportPeriodTest {

    private static ReportPeriod days(String first, String last) {
        return new ReportPeriod(start(LocalDate.parse(first)), start(LocalDate.parse(last).plusDays(1)));
    }

    private static Instant start(LocalDate day) {
        return day.atStartOfDay(ReportPeriod.ZONE).toInstant();
    }

    private static List<String> parts(String first, String last) {
        return days(first, last).parts().stream().map(p -> p.firstDay() + " " + p.lastDay()).toList();
    }

    @Test
    void aDayIsNotBrokenDownAndAWeekGoesByDay() {
        assertThat(parts("2026-12-24", "2026-12-24")).isEmpty();
        assertThat(parts("2026-12-21", "2026-12-27")).hasSize(7).startsWith("2026-12-21 2026-12-21")
                .endsWith("2026-12-27 2026-12-27");
    }

    @Test
    void aMonthGoesByWeeksFromMondayCutToTheMonth() {
        assertThat(parts("2026-12-01", "2026-12-31")).containsExactly("2026-12-01 2026-12-06",
                "2026-12-07 2026-12-13", "2026-12-14 2026-12-20", "2026-12-21 2026-12-27", "2026-12-28 2026-12-31");
    }

    @Test
    void aQuarterOrLongerGoesByMonthAndThePartsCoverThePeriodWithoutGaps() {
        assertThat(parts("2026-10-01", "2026-12-31")).containsExactly("2026-10-01 2026-10-31",
                "2026-11-01 2026-11-30", "2026-12-01 2026-12-31");
        ReportPeriod year = days("2026-04-01", "2027-03-31");
        List<ReportPeriod> months = year.parts();
        assertThat(months).hasSize(12);
        assertThat(months.getFirst().from()).isEqualTo(year.from());
        assertThat(months.getLast().to()).isEqualTo(year.to());
        for (int i = 1; i < months.size(); i++) {
            assertThat(months.get(i).from()).isEqualTo(months.get(i - 1).to());
        }
    }

    @Test
    void itMustRunForward() {
        Instant now = Instant.parse("2026-12-24T00:00:00Z");
        assertThatThrownBy(() -> new ReportPeriod(now, now)).isInstanceOf(InvalidComplaintException.class);
    }
}
