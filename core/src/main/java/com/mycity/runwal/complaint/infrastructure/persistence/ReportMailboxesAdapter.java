package com.mycity.runwal.complaint.infrastructure.persistence;

import com.mycity.runwal.complaint.application.port.ReportMailboxes;
import com.mycity.runwal.complaint.application.query.ReportMailboxView;
import com.mycity.runwal.complaint.domain.model.report.EmailAddress;
import com.mycity.runwal.shared.id.SocietyId;
import com.mycity.runwal.shared.id.TowerId;
import com.mycity.runwal.shared.id.UserId;
import java.time.Instant;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
class ReportMailboxesAdapter implements ReportMailboxes {

    private final MonthlyReportMailboxJpaRepository mailboxes;

    ReportMailboxesAdapter(MonthlyReportMailboxJpaRepository mailboxes) {
        this.mailboxes = mailboxes;
    }

    @Override
    public List<ReportMailboxView> all() {
        return mailboxes.findAll().stream().map(ReportMailboxesAdapter::view).toList();
    }

    @Override
    public List<ReportMailboxView> of(SocietyId societyId) {
        return mailboxes.findByKeySocietyIdOrderByKeyTowerId(societyId.value()).stream()
                .map(ReportMailboxesAdapter::view).toList();
    }

    @Override
    public void save(SocietyId societyId, TowerId towerId, EmailAddress email, UserId by, Instant at) {
        mailboxes.save(new MonthlyReportMailboxJpaEntity(key(societyId, towerId), email.value(), by.value(), at));
    }

    @Override
    public void remove(SocietyId societyId, TowerId towerId) {
        mailboxes.deleteById(key(societyId, towerId));
    }

    private static MonthlyReportMailboxJpaEntity.Key key(SocietyId societyId, TowerId towerId) {
        return new MonthlyReportMailboxJpaEntity.Key(societyId.value(), towerId.value());
    }

    private static ReportMailboxView view(MonthlyReportMailboxJpaEntity row) {
        return new ReportMailboxView(row.key.societyId(), row.key.towerId(), row.email);
    }
}
