package com.mycity.runwal.complaint.infrastructure.messaging;

import static org.assertj.core.api.Assertions.assertThat;

import com.mycity.runwal.complaint.application.query.ReportMailView;
import com.mycity.runwal.complaint.application.query.TowerReportsView;
import jakarta.mail.BodyPart;
import jakarta.mail.Multipart;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;
import java.time.YearMonth;
import org.junit.jupiter.api.Test;
import org.springframework.mail.javamail.JavaMailSenderImpl;

class SmtpReportMailerTest {

    private MimeMessage sent;
    private final JavaMailSenderImpl mailServer = new JavaMailSenderImpl() {
        @Override
        protected void doSend(MimeMessage[] messages, Object[] originals) {
            sent = messages[0];
        }
    };

    @Test
    void sendsBothReportsAsAttachments() throws Exception {
        new SmtpReportMailer(mailServer, "seva@example.org").send(new ReportMailView("tower@example.org",
                YearMonth.of(2026, 12), new TowerReportsView("B2 Radiant", new byte[] {1}, new byte[] {2, 2})));

        sent.saveChanges();
        assertThat(sent.getSubject()).isEqualTo("B2 Radiant: staff and attendance report, December 2026");
        assertThat(sent.getFrom()).containsExactly(new InternetAddress("seva@example.org"));
        assertThat(((InternetAddress) sent.getFrom()[0]).getPersonal()).isEqualTo("Garden City Seva");
        assertThat(sent.getAllRecipients()).containsExactly(new InternetAddress("tower@example.org"));

        Multipart parts = (Multipart) sent.getContent();
        assertThat(parts.getCount()).isEqualTo(3);
        assertAttachment(parts.getBodyPart(1), "staff-report-2026-12.pdf", new byte[] {1});
        assertAttachment(parts.getBodyPart(2), "attendance-2026-12.pdf", new byte[] {2, 2});
    }

    private static void assertAttachment(BodyPart part, String name, byte[] content) throws Exception {
        assertThat(part.getFileName()).isEqualTo(name);
        assertThat(part.getContentType()).startsWith("application/pdf");
        assertThat(part.getInputStream().readAllBytes()).isEqualTo(content);
    }
}
