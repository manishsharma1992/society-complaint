package com.mycity.runwal.complaint.infrastructure.media;

import com.openhtmltopdf.pdfboxout.PdfRendererBuilder;
import com.samskivert.mustache.Mustache;
import com.samskivert.mustache.Template;
import com.mycity.runwal.complaint.application.port.AttendancePrinter;
import com.mycity.runwal.complaint.application.port.StaffReportPrinter;
import com.mycity.runwal.complaint.application.query.StaffPerformanceView;
import com.mycity.runwal.complaint.domain.model.report.ReportPeriod;
import com.mycity.runwal.complaint.application.query.PrintedAttendanceView;
import com.mycity.runwal.complaint.application.query.PrintedStaffReportView;
import com.mycity.runwal.complaint.application.query.ShiftWorkedView;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.text.NumberFormat;
import java.time.LocalDate;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.function.ToLongFunction;
import java.util.stream.IntStream;
import org.springframework.stereotype.Component;

/** Fills a Mustache template (it escapes every value) and prints it with openhtmltopdf in the Mukta font. */
@Component
class PdfStaffReportPrinter implements StaffReportPrinter, AttendancePrinter {

    private static final String FOLDER = "/staff-report/";
    private static final String NOTHING = "–";

    private final Template template = Mustache.compiler().compile(text("staff-report.mustache"));
    private final Template attendanceTemplate = Mustache.compiler().compile(text("attendance.mustache"));

    @Override
    public byte[] print(PrintedStaffReportView report) {
        return pdf(html(report));
    }

    @Override
    public byte[] print(PrintedAttendanceView attendance) {
        return pdf(html(attendance));
    }

    /** One at a time: Seva's server has 1 GB, and a report takes a second. */
    private synchronized byte[] pdf(String html) {
        ByteArrayOutputStream pdf = new ByteArrayOutputStream();
        PdfRendererBuilder builder = new PdfRendererBuilder();
        builder.useFont(() -> open("Mukta-Regular.ttf"), "Mukta", 400, PdfRendererBuilder.FontStyle.NORMAL, true);
        builder.useFont(() -> open("Mukta-SemiBold.ttf"), "Mukta", 600, PdfRendererBuilder.FontStyle.NORMAL, true);
        builder.withHtmlContent(html, null);
        builder.toStream(pdf);
        try {
            builder.run();
        } catch (IOException e) {
            throw new UncheckedIOException("The report could not be printed", e);
        }
        return pdf.toByteArray();
    }

    String html(PrintedStaffReportView report) {
        Words words = new Words(report.language());
        List<PrintedStaffReportView.RowView> rows = report.rows();
        Map<String, Object> page = new HashMap<>();
        page.put("t", words.labels);
        page.put("society", report.society());
        page.put("place", report.tower() == null ? words.label("allTowers") : report.tower());
        page.put("oneTower", report.tower() != null);
        page.put("period", words.days(report.firstDay(), report.lastDay()));
        page.put("madeOn", words.day(report.madeOn()));
        page.put("madeBy", report.madeBy());
        long resolved = sum(rows, row -> row.performance().resolved());
        page.put("total", Map.of(
                "resolved", words.number(resolved),
                "onTime", words.share(sum(rows, row -> row.performance().resolvedWithinSla()), resolved),
                "assigned", words.number(sum(rows, row -> row.performance().assigned())),
                "hours", words.hours(sum(rows, row -> row.hours().minutes()))));
        page.put("hasRows", !rows.isEmpty());
        page.put("tooFewRatings", rows.stream().anyMatch(PdfStaffReportPrinter::tooFewRatings));
        page.put("hasParts", !report.parts().isEmpty());
        page.put("rows", rows.stream().map(row -> row(row, words)).toList());
        page.put("parts", report.parts().stream().map(part -> words.part(part.firstDay(), part.lastDay())).toList());
        page.put("partTotals", IntStream.range(0, report.parts().size()).mapToObj(i -> part(
                sum(rows, row -> row.perPart().get(i).resolved()), sum(rows, row -> row.perPart().get(i).minutes()),
                words)).toList());
        return template.execute(page);
    }

    String html(PrintedAttendanceView attendance) {
        Words words = new Words("en");
        Map<String, Object> page = new HashMap<>();
        page.put("t", words.labels);
        page.put("society", attendance.society());
        page.put("place", attendance.tower());
        page.put("period", words.days(attendance.firstDay(), attendance.lastDay()));
        page.put("madeOn", words.day(attendance.madeOn()));
        page.put("madeBy", attendance.madeBy());
        page.put("hasPeople", !attendance.people().isEmpty());
        page.put("people", attendance.people().stream().map(person -> person(person, words)).toList());
        return attendanceTemplate.execute(page);
    }

    private static Map<String, Object> person(PrintedAttendanceView.PersonView person, Words words) {
        return Map.of(
                "name", person.name(),
                "trade", person.trade() == null ? "" : words.label("trade." + person.trade()),
                "shifts", person.shifts().stream().map(shift -> shift(shift, words)).toList(),
                "days", person.daysPresent() == 1 ? words.label("dayPresent")
                        : words.label("daysPresent").replace("{0}", words.number(person.daysPresent())),
                "total", words.label("hourUnit").replace("{0}", words.hours(person.minutes())));
    }

    private static Map<String, String> shift(ShiftWorkedView shift, Words words) {
        ZonedDateTime in = shift.startedAt().atZone(ReportPeriod.ZONE);
        ZonedDateTime out = shift.endedAt() == null ? null : shift.endedAt().atZone(ReportPeriod.ZONE);
        String clockedOut = out == null ? words.label("noClockOut")
                : out.toLocalDate().equals(in.toLocalDate()) ? words.time(out)
                : words.time(out) + " (" + words.dayAndMonth(out.toLocalDate()) + ")";
        return Map.of(
                "date", words.dayAndMonth(in.toLocalDate()),
                "in", words.time(in),
                "out", clockedOut,
                "hours", words.hours(shift.minutes()),
                "status", words.label("review." + shift.review()));
    }

    private static Map<String, Object> row(PrintedStaffReportView.RowView row, Words words) {
        StaffPerformanceView performance = row.performance();
        return Map.of(
                "name", row.name(),
                "trade", row.trade() == null ? "" : words.label("trade." + row.trade()),
                "resolved", words.number(performance.resolved()),
                "onTime", words.share(performance.resolvedWithinSla(), performance.resolved()),
                "timeToFix", words.duration(performance.medianMinutesToResolve()),
                "rating", tooFewRatings(row) ? words.label("tooFew") : performance.averageStars() == null ? NOTHING
                        : words.number(performance.averageStars()) + " (" + words.number(performance.ratings()) + ")",
                "assigned", words.number(performance.assigned()),
                "shifts", words.number(row.hours().shifts()),
                "hours", words.hours(row.hours().minutes()),
                "perPart", row.perPart().stream().map(p -> part(p.resolved(), p.minutes(), words)).toList());
    }

    private static boolean tooFewRatings(PrintedStaffReportView.RowView row) {
        return row.performance().averageStars() == null && row.performance().ratings() > 0;
    }

    private static Map<String, String> part(long resolved, long minutes, Words words) {
        return Map.of("resolved", resolved == 0 ? NOTHING : words.number(resolved),
                "hours", minutes == 0 ? "" : words.label("hourUnit").replace("{0}", words.hours(minutes)));
    }

    private static long sum(List<PrintedStaffReportView.RowView> rows, ToLongFunction<PrintedStaffReportView.RowView> value) {
        return rows.stream().mapToLong(value).sum();
    }

    private static InputStream open(String file) {
        return PdfStaffReportPrinter.class.getResourceAsStream(FOLDER + file);
    }

    private static String text(String file) {
        try (InputStream in = open(file)) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** Labels, dates and numbers in the report's language, always with 0-9 digits. */
    private static final class Words {
        private final Map<String, String> labels = new HashMap<>();
        private final Locale locale;

        Words(String language) {
            locale = Locale.of(language, "IN");
            Properties file = new Properties();
            try (InputStreamReader in = new InputStreamReader(open("labels_" + language + ".properties"),
                    StandardCharsets.UTF_8)) {
                file.load(in);
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
            file.stringPropertyNames().forEach(name -> labels.put(name, file.getProperty(name)));
        }

        String label(String name) {
            return labels.getOrDefault(name, name);
        }

        String day(LocalDate day) {
            return DateTimeFormatter.ofPattern("d MMM yyyy", locale).format(day);
        }

        String dayAndMonth(LocalDate day) {
            return DateTimeFormatter.ofPattern("d MMM", locale).format(day);
        }

        String time(ZonedDateTime time) {
            return DateTimeFormatter.ofPattern("h:mm a", locale).format(time).toLowerCase(locale);
        }

        String days(LocalDate first, LocalDate last) {
            return first.equals(last) ? day(first) : day(first) + " – " + day(last);
        }

        /** "Mar" for a whole month, "7 Mar" for a day, "7–13 Mar" for anything else. */
        String part(LocalDate first, LocalDate last) {
            DateTimeFormatter dayAndMonth = DateTimeFormatter.ofPattern("d MMM", locale);
            if (first.equals(last)) {
                return dayAndMonth.format(first);
            }
            if (first.getDayOfMonth() == 1 && last.equals(first.with(TemporalAdjusters.lastDayOfMonth()))) {
                return DateTimeFormatter.ofPattern("MMM", locale).format(first);
            }
            return first.getMonth() == last.getMonth() ? first.getDayOfMonth() + "–" + dayAndMonth.format(last)
                    : dayAndMonth.format(first) + " – " + dayAndMonth.format(last);
        }

        String number(double value) {
            NumberFormat format = NumberFormat.getInstance(Locale.of("en", "IN"));
            format.setMaximumFractionDigits(1);
            return format.format(value);
        }

        String hours(long minutes) {
            return number(minutes / 60.0);
        }

        String share(long part, long whole) {
            return whole == 0 ? NOTHING : Math.round(100.0 * part / whole) + "%";
        }

        /** The two largest units, as on the screen: "2 d 4 h", "3 h 20 min". */
        String duration(Long minutes) {
            if (minutes == null) {
                return NOTHING;
            }
            long[] amounts = {minutes / 1440, minutes % 1440 / 60, minutes % 60};
            String[] units = {"unit.d", "unit.h", "unit.min"};
            int first = amounts[0] > 0 ? 0 : amounts[1] > 0 ? 1 : 2;
            List<String> words = new ArrayList<>();
            for (int i = first; i < Math.min(first + 2, 3); i++) {
                if (amounts[i] > 0 || i == first) {
                    words.add(label(units[i]).replace("{0}", String.valueOf(amounts[i])));
                }
            }
            return String.join(" ", words);
        }
    }
}
