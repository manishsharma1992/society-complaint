package com.mycity.runwal.integration;

import com.mycity.runwal.complaint.application.query.ComplaintParticipantsView;
import com.mycity.runwal.complaint.application.service.ComplaintQueryService;
import com.mycity.runwal.complaint.domain.event.ComplaintAssigned;
import com.mycity.runwal.complaint.domain.event.ComplaintCommented;
import com.mycity.runwal.complaint.domain.event.ComplaintEstimateGiven;
import com.mycity.runwal.complaint.domain.event.ComplaintLeftUnattended;
import com.mycity.runwal.complaint.domain.event.ComplaintRejected;
import com.mycity.runwal.complaint.domain.event.ComplaintResolved;
import com.mycity.runwal.complaint.domain.event.ComplaintWorkStarted;
import com.mycity.runwal.complaint.domain.model.complaint.ComplaintId;
import com.mycity.runwal.complaint.domain.model.complaint.ResolutionEstimate;
import com.mycity.runwal.identity.application.query.ContactView;
import com.mycity.runwal.identity.application.service.UserDirectoryService;
import com.mycity.runwal.notification.application.service.NotificationService;
import com.mycity.runwal.notification.domain.model.notice.Notice;
import com.mycity.runwal.notification.domain.model.notice.NoticeKind;
import com.mycity.runwal.shared.id.SocietyId;
import com.mycity.runwal.shared.id.UserId;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Complaint changes become WhatsApp notices for the people involved: the resident who raised it and the assignee.
 * Nobody is told about their own action. Runs after the change is committed, on another thread, so WhatsApp being
 * slow or down never slows or undoes a complaint change.
 */
@Component
class ComplaintNotices {

    private static final Logger log = LoggerFactory.getLogger(ComplaintNotices.class);

    private final ComplaintQueryService complaints;
    private final UserDirectoryService users;
    private final NotificationService notifications;

    ComplaintNotices(ComplaintQueryService complaints, UserDirectoryService users, NotificationService notifications) {
        this.complaints = complaints;
        this.users = users;
        this.notifications = notifications;
    }

    @Async
    @TransactionalEventListener(fallbackExecution = true)
    void on(ComplaintAssigned event) {
        about(event.societyId(), event.complaintId(), c -> {
            String staffName = users.contactOf(event.assignee()).map(ContactView::name).orElse(null);
            tell(c.raisedBy(), event.assignedBy(), c, NoticeKind.COMPLAINT_ASSIGNED,
                    c.title(), Objects.requireNonNullElse(staffName, ""));
            tell(event.assignee(), event.assignedBy(), c, NoticeKind.COMPLAINT_HANDED_TO_YOU, c.title());
        });
    }

    @Async
    @TransactionalEventListener(fallbackExecution = true)
    void on(ComplaintWorkStarted event) {
        about(event.societyId(), event.complaintId(),
                c -> tell(c.raisedBy(), event.startedBy(), c, NoticeKind.COMPLAINT_WORK_STARTED, c.title()));
    }

    @Async
    @TransactionalEventListener(fallbackExecution = true)
    void on(ComplaintResolved event) {
        about(event.societyId(), event.complaintId(),
                c -> tell(c.raisedBy(), event.resolvedBy(), c, NoticeKind.COMPLAINT_RESOLVED, c.title()));
    }

    @Async
    @TransactionalEventListener(fallbackExecution = true)
    void on(ComplaintRejected event) {
        about(event.societyId(), event.complaintId(), c -> tell(c.raisedBy(), event.rejectedBy(), c,
                NoticeKind.COMPLAINT_REJECTED, c.title(), event.reason()));
    }

    /** The resident hears about others' comments; the assignee about the resident's. Never the comment's text. */
    @Async
    @TransactionalEventListener(fallbackExecution = true)
    void on(ComplaintCommented event) {
        about(event.societyId(), event.complaintId(), c -> {
            UserId to = event.author().equals(c.raisedBy()) ? c.assignee() : c.raisedBy();
            tell(to, event.author(), c, NoticeKind.COMPLAINT_COMMENT, c.title());
        });
    }

    @Async
    @TransactionalEventListener(fallbackExecution = true)
    void on(ComplaintEstimateGiven event) {
        about(event.societyId(), event.complaintId(), c -> {
            String language = users.contactOf(c.raisedBy()).map(ContactView::language).orElse("en");
            tell(c.raisedBy(), event.givenBy(), c, NoticeKind.COMPLAINT_ON_HOLD, c.title(),
                    howLong(event.estimate(), language));
        });
    }

    @Async
    @TransactionalEventListener(fallbackExecution = true)
    void on(ComplaintLeftUnattended event) {
        about(event.societyId(), event.complaintId(), c -> {
            if (event.assignee() != null) {
                tell(event.assignee(), null, c, NoticeKind.COMPLAINT_NEEDS_ESTIMATE, c.title());
            } else {
                users.managersOf(event.societyId(), event.towerId())
                        .forEach(manager -> tell(manager, null, c, NoticeKind.COMPLAINT_UNASSIGNED, c.title()));
            }
        });
    }

    private static String howLong(ResolutionEstimate estimate, String language) {
        return switch (language) {
            case "hi" -> switch (estimate) {
                case THIRTY_MINUTES -> "30 मिनट";
                case ONE_HOUR -> "1 घंटे";
                case FIVE_HOURS -> "5 घंटे";
                case ONE_DAY -> "1 दिन";
            };
            case "mr" -> switch (estimate) {
                case THIRTY_MINUTES -> "30 मिनिटांसाठी";
                case ONE_HOUR -> "1 तासासाठी";
                case FIVE_HOURS -> "5 तासांसाठी";
                case ONE_DAY -> "1 दिवसासाठी";
            };
            default -> switch (estimate) {
                case THIRTY_MINUTES -> "30 minutes";
                case ONE_HOUR -> "1 hour";
                case FIVE_HOURS -> "5 hours";
                case ONE_DAY -> "1 day";
            };
        };
    }

    private void about(SocietyId societyId, ComplaintId complaintId, Consumer<ComplaintParticipantsView> send) {
        try {
            complaints.participants(societyId, complaintId).ifPresent(send);
        } catch (RuntimeException e) {
            log.warn("WhatsApp notice for complaint {} was not sent", complaintId.value(), e);
        }
    }

    private void tell(UserId to, UserId actor, ComplaintParticipantsView complaint, NoticeKind kind,
                      String... params) {
        if (to != null && !to.equals(actor)) {
            notifications.tell(to, new Notice(kind, complaint.complaintId(), List.of(params)));
        }
    }
}
