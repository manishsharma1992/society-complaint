package com.mycity.runwal.complaint.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;

import com.mycity.runwal.complaint.application.command.SendMonthlyReportCommand;
import com.mycity.runwal.complaint.application.port.ComplaintsAddOn;
import com.mycity.runwal.complaint.application.port.ReportMailboxes;
import com.mycity.runwal.complaint.application.port.SentReports;
import com.mycity.runwal.complaint.application.query.ReportMailView;
import com.mycity.runwal.complaint.application.query.ReportMailboxView;
import com.mycity.runwal.complaint.application.query.TowerReportsView;
import com.mycity.runwal.shared.id.SocietyId;
import com.mycity.runwal.shared.id.TowerId;
import java.time.Clock;
import java.time.Instant;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class MonthlyReportServiceTest {

    private static final YearMonth DECEMBER = YearMonth.of(2026, 12);
    private static final TowerReportsView REPORTS = new TowerReportsView("B2 Radiant", new byte[] {1}, new byte[] {2});
    private static final SendMonthlyReportCommand SEND =
            new SendMonthlyReportCommand(1, 7, DECEMBER, "tower@example.org");

    private final StaffReportDocumentService documents = mock(StaffReportDocumentService.class);
    private final List<ReportMailView> sent = new ArrayList<>();
    private final ReportMailboxes mailboxes = mock(ReportMailboxes.class);
    private final List<String> marked = new ArrayList<>();
    private boolean switchedOn = true;
    private boolean mailServerWorks = true;

    private final MonthlyReportService service = new MonthlyReportService(documents, new ComplaintsAddOn() {
        @Override
        public boolean isOnFor(SocietyId societyId) {
            return true;
        }

        @Override
        public boolean isOnIn(SocietyId societyId, TowerId towerId) {
            return switchedOn;
        }
    }, new SentReports() {
        @Override
        public boolean wasSent(SocietyId societyId, TowerId towerId, YearMonth month) {
            return marked.contains(towerId.value() + " " + month);
        }

        @Override
        public void markSent(SocietyId societyId, TowerId towerId, YearMonth month, Instant at) {
            marked.add(towerId.value() + " " + month);
        }
    }, mailboxes, mail -> {
        if (!mailServerWorks) {
            throw new IllegalArgumentException("refused");
        }
        sent.add(mail);
    }, Clock.fixed(Instant.parse("2027-01-01T03:30:00Z"), ZoneOffset.UTC));

    @BeforeEach
    void decemberHasReports() {
        given(documents.monthFor(any(), any(), any())).willReturn(Optional.empty());
        given(documents.monthFor(new SocietyId(1), new TowerId(7), DECEMBER)).willReturn(Optional.of(REPORTS));
    }

    @Test
    void everyTowerWithAnAddressIsToBeSentItsReports() {
        given(mailboxes.all()).willReturn(List.of(new ReportMailboxView(1, 7, "tower@example.org"),
                new ReportMailboxView(2, 50, "other@example.org")));

        assertThat(service.toSend(DECEMBER)).containsExactly(SEND,
                new SendMonthlyReportCommand(2, 50, DECEMBER, "other@example.org"));
    }

    @Test
    void sendsATowersReportsOnce() {
        assertThat(service.send(SEND)).isTrue();
        assertThat(service.send(SEND)).as("already sent").isFalse();

        assertThat(sent).containsExactly(new ReportMailView("tower@example.org", DECEMBER, REPORTS));
        assertThat(marked).containsExactly("7 2026-12");
    }

    @Test
    void aTowerThatDoesNotUseTheAppGetsNoEmail() {
        switchedOn = false;

        assertThat(service.send(SEND)).isFalse();
        assertThat(sent).isEmpty();
    }

    @Test
    void aMonthWithNothingToReportSendsNothing() {
        assertThat(service.send(new SendMonthlyReportCommand(1, 7, YearMonth.of(2026, 11), "tower@example.org"))).isFalse();
        assertThat(sent).isEmpty();
        assertThat(marked).isEmpty();
    }

    @Test
    void anEmailThatWasRefusedIsTriedAgain() {
        mailServerWorks = false;
        assertThatThrownBy(() -> service.send(SEND)).hasMessage("refused");
        assertThat(marked).isEmpty();

        mailServerWorks = true;
        assertThat(service.send(SEND)).isTrue();
    }
}
