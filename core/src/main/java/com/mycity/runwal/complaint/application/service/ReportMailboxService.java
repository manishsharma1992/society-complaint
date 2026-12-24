package com.mycity.runwal.complaint.application.service;

import com.mycity.runwal.complaint.application.command.SetReportMailboxCommand;
import com.mycity.runwal.complaint.application.port.CurrentActor;
import com.mycity.runwal.complaint.application.port.ReportLabels;
import com.mycity.runwal.complaint.application.port.ReportMailboxes;
import com.mycity.runwal.complaint.application.query.ListReportMailboxesQuery;
import com.mycity.runwal.complaint.application.query.ReportMailboxView;
import com.mycity.runwal.complaint.domain.exception.InvalidComplaintException;
import com.mycity.runwal.complaint.domain.model.actor.Actor;
import com.mycity.runwal.complaint.domain.model.report.EmailAddress;
import com.mycity.runwal.complaint.domain.service.ComplaintAccessPolicy;
import com.mycity.runwal.shared.ddd.annotation.ApplicationService;
import com.mycity.runwal.shared.id.SocietyId;
import com.mycity.runwal.shared.id.TowerId;
import java.time.Clock;
import java.util.List;
import org.springframework.transaction.annotation.Transactional;

/** The society admin says where each tower's monthly report goes. */
@ApplicationService
public class ReportMailboxService {

    private final ReportMailboxes mailboxes;
    private final ReportLabels labels;
    private final ComplaintAccessPolicy policy;
    private final CurrentActor currentActor;
    private final Clock clock;

    public ReportMailboxService(ReportMailboxes mailboxes, ReportLabels labels, ComplaintAccessPolicy policy,
                                CurrentActor currentActor, Clock clock) {
        this.mailboxes = mailboxes;
        this.labels = labels;
        this.policy = policy;
        this.currentActor = currentActor;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public List<ReportMailboxView> list(ListReportMailboxesQuery query) {
        SocietyId societyId = new SocietyId(query.societyId());
        requireSocietyAdmin(societyId);
        return mailboxes.of(societyId);
    }

    @Transactional
    public List<ReportMailboxView> set(SetReportMailboxCommand command) {
        SocietyId societyId = new SocietyId(command.societyId());
        TowerId towerId = new TowerId(command.towerId());
        Actor actor = requireSocietyAdmin(societyId);
        if (command.email() == null || command.email().isBlank()) {
            mailboxes.remove(societyId, towerId);
        } else {
            EmailAddress email = new EmailAddress(command.email());
            if (labels.tower(societyId, towerId).isEmpty()) {
                throw new InvalidComplaintException("This society has no such tower");
            }
            mailboxes.save(societyId, towerId, email, actor.userId(), clock.instant());
        }
        return mailboxes.of(societyId);
    }

    private Actor requireSocietyAdmin(SocietyId societyId) {
        Actor actor = currentActor.actor();
        if (!policy.mayManageReportMailboxes(actor, societyId)) {
            throw new ActionNotAllowedException("Only the society admin decides where the monthly reports go");
        }
        return actor;
    }
}
