package com.mycity.runwal.complaint.infrastructure.media;

import static org.assertj.core.api.Assertions.assertThat;

import com.mycity.runwal.complaint.application.query.HoursWorkedView;
import com.mycity.runwal.complaint.application.query.StaffPerformanceView;
import com.mycity.runwal.complaint.application.query.PrintedStaffReportView;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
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

    @Test
    void saysSoWhenThereIsNobodyToShow() {
        assertThat(printer.html(year("mr", 0))).contains("दाखवण्यासाठी कर्मचारी नाहीत.").doesNotContain("<tbody>");
    }
}
