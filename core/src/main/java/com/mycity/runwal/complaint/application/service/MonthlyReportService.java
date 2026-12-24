package com.mycity.runwal.complaint.application.service;

import com.mycity.runwal.complaint.application.command.SendMonthlyReportCommand;
import com.mycity.runwal.complaint.application.port.ComplaintsAddOn;
import com.mycity.runwal.complaint.application.port.ReportMailboxes;
import com.mycity.runwal.complaint.application.port.ReportMailer;
import com.mycity.runwal.complaint.application.port.SentReports;
import com.mycity.runwal.complaint.application.query.ReportMailView;
import com.mycity.runwal.complaint.application.query.TowerReportsView;
import com.mycity.runwal.shared.ddd.annotation.ApplicationService;
import com.mycity.runwal.shared.id.SocietyId;
import com.mycity.runwal.shared.id.TowerId;
import java.time.Clock;
import java.time.YearMonth;
import java.util.List;
import java.util.Optional;

/**
 * Emails a tower's committee the staff and attendance reports of a month, once. Not transactional: no database
 * connection is held while talking to the mail server.
 */
@ApplicationService
public class MonthlyReportService {

    private final StaffReportDocumentService documents;
    private final ComplaintsAddOn addOn;
    private final SentReports sentReports;
    private final ReportMailboxes mailboxes;
    private final ReportMailer mailer;
    private final Clock clock;

    public MonthlyReportService(StaffReportDocumentService documents, ComplaintsAddOn addOn, SentReports sentReports,
                                ReportMailboxes mailboxes, ReportMailer mailer, Clock clock) {
        this.documents = documents;
        this.addOn = addOn;
        this.sentReports = sentReports;
        this.mailboxes = mailboxes;
        this.mailer = mailer;
        this.clock = clock;
    }

    /** One for every tower that has an address. */
    public List<SendMonthlyReportCommand> toSend(YearMonth month) {
        return mailboxes.all().stream()
                .map(box -> new SendMonthlyReportCommand(box.societyId(), box.towerId(), month, box.email())).toList();
    }

    /** @return whether an email went out: not for a tower that does not use the app, was sent it, or had no work */
    public boolean send(SendMonthlyReportCommand command) {
        SocietyId societyId = new SocietyId(command.societyId());
        TowerId towerId = new TowerId(command.towerId());
        if (!addOn.isOnIn(societyId, towerId) || sentReports.wasSent(societyId, towerId, command.month())) {
            return false;
        }
        Optional<TowerReportsView> reports = documents.monthFor(societyId, towerId, command.month());
        if (reports.isEmpty()) {
            return false;
        }
        mailer.send(new ReportMailView(command.email(), command.month(), reports.get()));
        sentReports.markSent(societyId, towerId, command.month(), clock.instant());
        return true;
    }
}
