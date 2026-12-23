package com.mycity.runwal.complaint.application.service;

import com.mycity.runwal.complaint.application.port.DomainEventPublisher;
import com.mycity.runwal.complaint.application.query.WaitingComplaintView;
import com.mycity.runwal.complaint.domain.model.complaint.ComplaintId;
import com.mycity.runwal.complaint.domain.model.complaint.ComplaintRepository;
import com.mycity.runwal.shared.ddd.annotation.ApplicationService;
import com.mycity.runwal.shared.id.SocietyId;
import java.time.Clock;
import java.util.List;
import org.springframework.transaction.annotation.Transactional;

/** Reminds people of complaints left waiting. Run by the system's timers: there is no caller to check. */
@ApplicationService
public class ComplaintReminderService {

    private final ComplaintRepository complaints;
    private final DomainEventPublisher eventPublisher;
    private final Clock clock;

    public ComplaintReminderService(ComplaintRepository complaints, DomainEventPublisher eventPublisher, Clock clock) {
        this.complaints = complaints;
        this.eventPublisher = eventPublisher;
        this.clock = clock;
    }

    /** Every complaint that still needs a timer, after a restart. */
    @Transactional(readOnly = true)
    public List<WaitingComplaintView> waiting() {
        return complaints.findWaiting().stream()
                .flatMap(c -> c.reminderDueAt().map(due -> new WaitingComplaintView(c.societyId(), c.id(), due)).stream())
                .toList();
    }

    @Transactional
    public void remindIfDue(SocietyId societyId, ComplaintId complaintId) {
        complaints.findById(societyId, complaintId).ifPresent(complaint -> {
            complaint.remindIfDue(clock.instant());
            complaints.save(complaint);
            eventPublisher.publish(complaint.pullDomainEvents());
        });
    }
}
