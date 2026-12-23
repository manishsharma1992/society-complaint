package com.mycity.runwal.complaint.infrastructure.messaging;

import com.mycity.runwal.complaint.application.query.WaitingComplaintView;
import com.mycity.runwal.complaint.application.service.ComplaintReminderService;
import com.mycity.runwal.complaint.domain.event.ComplaintAssigned;
import com.mycity.runwal.complaint.domain.event.ComplaintRaised;
import com.mycity.runwal.complaint.domain.model.complaint.Complaint;
import com.mycity.runwal.complaint.domain.model.complaint.ComplaintId;
import com.mycity.runwal.shared.id.SocietyId;
import java.time.Duration;
import java.time.Instant;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * One timer per waiting complaint, so nothing polls and the database can still sleep. When a timer fires, the
 * complaint itself decides whether a reminder is due. Timers live in memory and are set again at start-up.
 */
@Component
class ComplaintReminderTimers {

    private static final Logger log = LoggerFactory.getLogger(ComplaintReminderTimers.class);
    /** The database rounds times, so a timer set for the exact moment could fire a hair too early. */
    private static final Duration MARGIN = Duration.ofSeconds(1);

    private final ComplaintReminderService reminders;
    private final TaskScheduler scheduler;

    ComplaintReminderTimers(ComplaintReminderService reminders, TaskScheduler scheduler) {
        this.reminders = reminders;
        this.scheduler = scheduler;
    }

    @TransactionalEventListener(fallbackExecution = true)
    void on(ComplaintRaised event) {
        set(event.societyId(), event.complaintId(), event.occurredOn().plus(Complaint.REMINDER_AFTER));
    }

    @TransactionalEventListener(fallbackExecution = true)
    void on(ComplaintAssigned event) {
        set(event.societyId(), event.complaintId(), event.occurredOn().plus(Complaint.REMINDER_AFTER));
    }

    @EventListener(ApplicationReadyEvent.class)
    void setAgainAfterARestart() {
        try {
            for (WaitingComplaintView waiting : reminders.waiting()) {
                set(waiting.societyId(), waiting.complaintId(), waiting.reminderDueAt());
            }
        } catch (RuntimeException e) {
            log.warn("Reminder timers were not restored; complaints already waiting get no reminder", e);
        }
    }

    private void set(SocietyId societyId, ComplaintId complaintId, Instant at) {
        scheduler.schedule(() -> remind(societyId, complaintId), at.plus(MARGIN));
    }

    private void remind(SocietyId societyId, ComplaintId complaintId) {
        try {
            reminders.remindIfDue(societyId, complaintId);
        } catch (RuntimeException e) {
            log.warn("Reminder for complaint {} failed", complaintId.value(), e);
        }
    }
}
