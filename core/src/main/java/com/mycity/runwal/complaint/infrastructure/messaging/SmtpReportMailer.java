package com.mycity.runwal.complaint.infrastructure.messaging;

import com.mycity.runwal.complaint.application.port.ReportMailer;
import com.mycity.runwal.complaint.application.query.ReportMailView;
import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import java.io.UnsupportedEncodingException;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.mail.MailPreparationException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Component;

/** Sends from the Garden City Seva Gmail account ({@code spring.mail}). */
@Component
class SmtpReportMailer implements ReportMailer {

    private static final String PDF = "application/pdf";

    private final JavaMailSender mailServer;
    private final String from;

    SmtpReportMailer(JavaMailSender mailServer, @Value("${spring.mail.username:}") String from) {
        this.mailServer = mailServer;
        this.from = from;
    }

    @Override
    public void send(ReportMailView mail) {
        String tower = mail.reports().tower();
        String month = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH).format(mail.month());
        MimeMessage message = mailServer.createMimeMessage();
        try {
            MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");
            helper.setFrom(from, "Garden City Seva");
            helper.setTo(mail.to());
            helper.setSubject(tower + ": staff and attendance report, " + month);
            helper.setText("""
                    Hello,

                    Attached are the reports for %s for %s:
                    - Staff report: the complaints each staff member worked on, and their hours
                    - Attendance: every shift, with clock-in and clock-out times

                    Garden City Seva sends this email on the 1st of every month.
                    """.formatted(tower, month));
            helper.addAttachment("staff-report-" + mail.month() + ".pdf", new ByteArrayResource(mail.reports().staffReport()), PDF);
            helper.addAttachment("attendance-" + mail.month() + ".pdf", new ByteArrayResource(mail.reports().attendance()), PDF);
        } catch (MessagingException | UnsupportedEncodingException e) {
            throw new MailPreparationException(e);
        }
        mailServer.send(message);
    }
}
