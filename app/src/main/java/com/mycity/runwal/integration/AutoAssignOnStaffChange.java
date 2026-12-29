package com.mycity.runwal.integration;

import com.mycity.runwal.complaint.application.service.AutoAssignmentService;
import com.mycity.runwal.identity.domain.event.StaffTowersChanged;
import com.mycity.runwal.shared.id.SocietyId;
import com.mycity.runwal.workforce.domain.event.ShiftStarted;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

/** A staff member who starts a shift or gets other towers may be free for a waiting complaint. */
@Component
class AutoAssignOnStaffChange {

    private static final Logger log = LoggerFactory.getLogger(AutoAssignOnStaffChange.class);

    private final AutoAssignmentService autoAssignment;

    AutoAssignOnStaffChange(AutoAssignmentService autoAssignment) {
        this.autoAssignment = autoAssignment;
    }

    @TransactionalEventListener(fallbackExecution = true)
    void on(ShiftStarted event) {
        assignWaiting(event.societyId());
    }

    @TransactionalEventListener(fallbackExecution = true)
    void on(StaffTowersChanged event) {
        assignWaiting(event.societyId());
    }

    private void assignWaiting(SocietyId societyId) {
        try {
            autoAssignment.assignWaiting(societyId);
        } catch (RuntimeException e) {
            log.warn("Automatic assignment after a staff change failed in society {}", societyId.value(), e);
        }
    }
}
