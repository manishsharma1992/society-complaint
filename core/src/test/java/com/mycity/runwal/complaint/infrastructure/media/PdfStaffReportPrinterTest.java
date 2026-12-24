package com.mycity.runwal.complaint.infrastructure.media;

import static org.assertj.core.api.Assertions.assertThat;

import com.mycity.runwal.complaint.application.query.HoursWorkedView;
import com.mycity.runwal.complaint.application.query.StaffPerformanceView;
import com.mycity.runwal.shared.id.UserId;
import com.mycity.runwal.complaint.application.query.PrintedAttendanceView;
import com.mycity.runwal.complaint.application.query.PrintedStaffReportView;
import com.mycity.runwal.complaint.application.query.ShiftWorkedView;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.stream.IntStream;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.Test;

class PdfStaffReportPrinterTest {

    private final PdfStaffReportPrinter printer = new PdfStaffReportPrinter();

    private static PrintedStaffReportView year(String language, int staff) {
        List<PrintedStaffReportView.PartView> months = IntStream.rangeClosed(1, 12).mapToObj(month -> new PrintedStaffReportView.PartView(
                LocalDate.of(2026, month, 1), LocalDate.of(2026, month, 1).plusMonths(1).minusDays(1))).toList();
        List<PrintedStaffReportView.RowView> rows = IntStream.range(0, staff).mapToObj(i -> new PrintedStaffReportView.RowView(
                i == 0 ? "सुनीता <Deshpande> & क्षितिज" : "Suresh Pawar " + i, i % 2 == 0 ? "PLUMBER" : null,
                new HoursWorkedView(52, 24_630), new StaffPerformanceView(30 + i, 70, 66, 61, 1, 25L, 200L, 56, 3, 1, 4.5, 12),
                IntStream.range(0, 12).mapToObj(m -> new PrintedStaffReportView.PartResultView(m == 11 ? 0 : 2_190, m % 6)).toList()))
                .toList();
        return new PrintedStaffReportView("Runwal MyCity", "B2 Radiant", LocalDate.of(2026, 1, 1),
                LocalDate.of(2026, 12, 31), LocalDate.of(2026, 12, 24), "Asha Patil", language, months, rows);
    }

    @Test
    void fillsInTheNumbersAndEscapesNames() {
        String html = printer.html(year("en", 1));

        assertThat(html).contains("Staff report: B2 Radiant", "1 Jan 2026 – 31 Dec 2026", "सुनीता &lt;Deshpande&gt; &amp; क्षितिज",
                "Plumber", "410.5", "92%", "3 h 20 min", "36.5 h", "Hours cover work in all towers").doesNotContain("{{", "<Deshpande>");
    }

    @Test
    void printsInEveryLanguageAndContinuesOnTheNextPage() throws IOException {
        for (String language : List.of("en", "hi", "mr")) {
            byte[] pdf = printer.print(year(language, language.equals("en") ? 40 : 3));
            Files.write(Path.of("target", "staff-report-" + language + ".pdf"), pdf); // to look at
            try (PDDocument document = Loader.loadPDF(pdf)) {
                assertThat(new PDFTextStripper().getText(document)).contains("Suresh Pawar 2", "B2 Radiant", "410.5", "4.5 (12)");
                assertThat(document.getNumberOfPages()).isGreaterThan(language.equals("en") ? 2 : 0);
            }
        }
    }

    private static PrintedStaffReportView rated(Double stars, int ratings, String trade) {
        return new PrintedStaffReportView("Runwal MyCity", "B2 Radiant", LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 31),
                LocalDate.of(2027, 1, 1), "Garden City Seva", "en", List.of(), List.of(new PrintedStaffReportView.RowView("Anil", trade,
                HoursWorkedView.NONE, new StaffPerformanceView(30, 5, 5, 5, 0, 25L, 200L, 5, 0, 0, stars, ratings), List.of())));
    }

    @Test
    void aHiddenAverageSaysTooFewAndWhy() {
        assertThat(printer.html(rated(null, 4, null))).contains("Too few", "at least 5 ratings");
        assertThat(printer.html(rated(4.2, 5, null))).contains("4.2 (5)").doesNotContain("Too few", "at least 5 ratings");
        assertThat(printer.html(rated(null, 0, null))).doesNotContain("Too few", "at least 5 ratings");
    }

    @Test
    void whoeverLeftIsMarkedInEveryLanguage() {
        assertThat(printer.html(rated(null, 0, "LEFT"))).contains("<td class=\"l\">Left</td>");
        for (String language : List.of("hi", "mr")) {
            PrintedStaffReportView en = rated(null, 0, "LEFT");
            assertThat(printer.html(new PrintedStaffReportView(en.society(), en.tower(), en.firstDay(), en.lastDay(), en.madeOn(),
                    en.madeBy(), language, en.parts(), en.rows()))).doesNotContain("trade.LEFT");
        }
    }

    @Test
    void saysSoWhenThereIsNobodyToShow() {
        assertThat(printer.html(year("mr", 0))).contains("दाखवण्यासाठी कर्मचारी नाहीत.").doesNotContain("<tbody>");
    }

    private static ShiftWorkedView shift(String in, String out, long minutes, String review) {
        return new ShiftWorkedView(new UserId(30), Instant.parse(in), out == null ? null : Instant.parse(out), minutes, review);
    }

    private static PrintedAttendanceView december(List<PrintedAttendanceView.PersonView> people) {
        return new PrintedAttendanceView("Runwal MyCity", "B2 Radiant", LocalDate.of(2026, 12, 1),
                LocalDate.of(2026, 12, 31), LocalDate.of(2027, 1, 1), "Garden City Seva", people);
    }

    private String attendanceOf(int daysPresent, ShiftWorkedView... shifts) {
        return printer.html(december(List.of(new PrintedAttendanceView.PersonView("सुनीता <Deshpande>", "GARDENER",
                List.of(shifts), daysPresent, 12_240))));
    }

    @Test
    void attendanceShowsEachShiftAndWhatCounts() {
        String html = attendanceOf(24,
                shift("2026-12-01T02:32:00Z", "2026-12-01T11:01:00Z", 509, "CONFIRMED"),
                shift("2026-12-02T02:40:00Z", "2026-12-02T11:10:00Z", 510, "NOT_REVIEWED"),
                shift("2026-12-03T02:40:00Z", "2026-12-03T11:10:00Z", 0, "DISPUTED"));

        assertThat(html).contains("Attendance: B2 Radiant", "1 Dec 2026 – 31 Dec 2026", "सुनीता &lt;Deshpande&gt;", "Gardener",
                "1 Dec", "8:02 am", "4:31 pm", "8.5", "Confirmed", "Not reviewed yet", "Disputed, not counted",
                "24 days present", "204 h", "Hours cover work in all towers").doesNotContain("{{", "<Deshpande>", "day the report was made");
        assertThat(attendanceOf(1, shift("2026-12-01T02:32:00Z", "2026-12-01T11:01:00Z", 509, "CONFIRMED")))
                .contains("1 day present");
    }

    @Test
    void aNightShiftShowsTheDayItEnded() {
        assertThat(attendanceOf(1, shift("2026-12-01T14:30:00Z", "2026-12-02T02:35:00Z", 725, "CONFIRMED")))
                .contains("8:00 pm", "8:05 am (2 Dec)");
    }

    @Test
    void aShiftWithoutClockOutSaysSo() {
        assertThat(attendanceOf(1, shift("2026-12-01T02:32:00Z", null, 960, "NOT_REVIEWED"))).contains("No clock-out");
    }

    @Test
    void attendanceWithoutShiftsSaysSo() {
        assertThat(printer.html(december(List.of()))).contains("No shifts in this period.");
    }

    @Test
    void aFullMonthOfAttendancePrints() throws IOException {
        List<ShiftWorkedView> month = IntStream.rangeClosed(1, 26).mapToObj(day -> shift(
                "2026-12-%02dT02:32:00Z".formatted(day), "2026-12-%02dT11:01:00Z".formatted(day), day == 9 ? 0 : 509,
                day == 9 ? "DISPUTED" : day % 5 == 0 ? "NOT_REVIEWED" : "CONFIRMED")).toList();
        byte[] pdf = printer.print(december(IntStream.rangeClosed(1, 12).mapToObj(i -> new PrintedAttendanceView.PersonView(
                "Suresh Pawar " + i, "TOWER_SECURITY_DAY", month, 25, 12_725)).toList()));

        Files.write(Path.of("target", "attendance.pdf"), pdf); // to look at
        try (PDDocument document = Loader.loadPDF(pdf)) {
            assertThat(new PDFTextStripper().getText(document)).contains("Suresh Pawar 12", "Tower security (day)", "26 Dec");
        }
    }
}
