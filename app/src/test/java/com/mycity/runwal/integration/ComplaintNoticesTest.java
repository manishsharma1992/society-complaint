package com.mycity.runwal.integration;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import com.mycity.runwal.complaint.application.query.ComplaintParticipantsView;
import com.mycity.runwal.complaint.application.service.ComplaintQueryService;
import com.mycity.runwal.complaint.domain.event.ComplaintAssigned;
import com.mycity.runwal.complaint.domain.event.ComplaintCommented;
import com.mycity.runwal.complaint.domain.event.ComplaintEstimateGiven;
import com.mycity.runwal.complaint.domain.event.ComplaintLeftUnattended;
import com.mycity.runwal.complaint.domain.model.complaint.ResolutionEstimate;
import com.mycity.runwal.shared.id.TowerId;
import com.mycity.runwal.complaint.domain.event.ComplaintRejected;
import com.mycity.runwal.complaint.domain.event.ComplaintResolved;
import com.mycity.runwal.complaint.domain.event.ComplaintWorkStarted;
import com.mycity.runwal.complaint.domain.model.complaint.ComplaintId;
import com.mycity.runwal.identity.application.query.ContactView;
import com.mycity.runwal.identity.application.service.UserDirectoryService;
import com.mycity.runwal.notification.application.service.NotificationService;
import com.mycity.runwal.notification.domain.model.notice.Notice;
import com.mycity.runwal.notification.domain.model.notice.NoticeKind;
import com.mycity.runwal.shared.id.SocietyId;
import com.mycity.runwal.shared.id.UserId;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class ComplaintNoticesTest {

    private static final SocietyId SOCIETY = new SocietyId(1);
    private static final ComplaintId LEAK = new ComplaintId(42);
    private static final UserId RESIDENT = new UserId(10);
    private static final UserId STAFF = new UserId(30);
    private static final UserId ADMIN = new UserId(1);
    private static final Instant AT = Instant.parse("2026-12-04T08:00:00Z");

    private final ComplaintQueryService complaints = mock(ComplaintQueryService.class);
    private final UserDirectoryService users = mock(UserDirectoryService.class);
    private final NotificationService notifications = mock(NotificationService.class);
    private final ComplaintNotices notices = new ComplaintNotices(complaints, users, notifications);

    private void leak(UserId assignee) {
        given(complaints.participants(SOCIETY, LEAK))
                .willReturn(Optional.of(new ComplaintParticipantsView(42, RESIDENT, assignee, "Leaking tap")));
        given(users.contactOf(STAFF)).willReturn(Optional.of(new ContactView("+919000000030", "Raju", false, "en")));
    }

    @Test
    void anAssignmentTellsTheResidentWhoAndTheStaffMemberTheJob() {
        leak(STAFF);

        notices.on(new ComplaintAssigned(LEAK, SOCIETY, STAFF, ADMIN, AT));

        verify(notifications).tell(RESIDENT, new Notice(NoticeKind.COMPLAINT_ASSIGNED, 42, List.of("Leaking tap", "Raju")));
        verify(notifications).tell(STAFF, new Notice(NoticeKind.COMPLAINT_HANDED_TO_YOU, 42, List.of("Leaking tap")));
    }

    @Test
    void staffTakingAJobThemselvesAreNotToldAboutIt() {
        leak(STAFF);

        notices.on(new ComplaintAssigned(LEAK, SOCIETY, STAFF, STAFF, AT));

        verify(notifications).tell(RESIDENT, new Notice(NoticeKind.COMPLAINT_ASSIGNED, 42, List.of("Leaking tap", "Raju")));
        verify(notifications, never()).tell(STAFF, new Notice(NoticeKind.COMPLAINT_HANDED_TO_YOU, 42, List.of("Leaking tap")));
    }

    @Test
    void anAutomaticAssignmentTellsBothTheResidentAndTheStaffMember() {
        leak(STAFF);

        notices.on(new ComplaintAssigned(LEAK, SOCIETY, STAFF, null, AT));

        verify(notifications).tell(RESIDENT, new Notice(NoticeKind.COMPLAINT_ASSIGNED, 42, List.of("Leaking tap", "Raju")));
        verify(notifications).tell(STAFF, new Notice(NoticeKind.COMPLAINT_HANDED_TO_YOU, 42, List.of("Leaking tap")));
    }

    @Test
    void theResidentHearsAboutWorkResolutionAndRejection() {
        leak(STAFF);

        notices.on(new ComplaintWorkStarted(LEAK, SOCIETY, STAFF, AT));
        notices.on(new ComplaintResolved(LEAK, SOCIETY, STAFF, AT));
        notices.on(new ComplaintRejected(LEAK, SOCIETY, ADMIN, "Not a society matter", AT));

        verify(notifications).tell(RESIDENT, new Notice(NoticeKind.COMPLAINT_WORK_STARTED, 42, List.of("Leaking tap")));
        verify(notifications).tell(RESIDENT, new Notice(NoticeKind.COMPLAINT_RESOLVED, 42, List.of("Leaking tap")));
        verify(notifications).tell(RESIDENT,
                new Notice(NoticeKind.COMPLAINT_REJECTED, 42, List.of("Leaking tap", "Not a society matter")));
    }

    @Test
    void theResidentIsToldHowLongInTheirLanguage() {
        leak(STAFF);
        notices.on(new ComplaintEstimateGiven(LEAK, SOCIETY, ResolutionEstimate.FIVE_HOURS, STAFF, AT));
        verify(notifications).tell(RESIDENT, new Notice(NoticeKind.COMPLAINT_ON_HOLD, 42, List.of("Leaking tap", "5 hours")));

        given(users.contactOf(RESIDENT)).willReturn(Optional.of(new ContactView("+919000000010", "Asha", false, "hi")));
        notices.on(new ComplaintEstimateGiven(LEAK, SOCIETY, ResolutionEstimate.FIVE_HOURS, STAFF, AT));
        verify(notifications).tell(RESIDENT, new Notice(NoticeKind.COMPLAINT_ON_HOLD, 42, List.of("Leaking tap", "5 घंटे")));
    }

    @Test
    void aWaitingComplaintRemindsTheAssigneeOrElseTheManagers() {
        leak(STAFF);
        TowerId tower = new TowerId(7);
        given(users.managersOf(SOCIETY, tower)).willReturn(List.of(ADMIN, new UserId(2)));

        notices.on(new ComplaintLeftUnattended(LEAK, SOCIETY, tower, STAFF, AT));
        verify(notifications).tell(STAFF, new Notice(NoticeKind.COMPLAINT_NEEDS_ESTIMATE, 42, List.of("Leaking tap")));
        verify(notifications, never()).tell(ADMIN, new Notice(NoticeKind.COMPLAINT_UNASSIGNED, 42, List.of("Leaking tap")));

        notices.on(new ComplaintLeftUnattended(LEAK, SOCIETY, tower, null, AT));
        verify(notifications).tell(ADMIN, new Notice(NoticeKind.COMPLAINT_UNASSIGNED, 42, List.of("Leaking tap")));
        verify(notifications).tell(new UserId(2), new Notice(NoticeKind.COMPLAINT_UNASSIGNED, 42, List.of("Leaking tap")));
    }

    @Test
    void aCommentGoesToTheOtherSide() {
        leak(STAFF);

        notices.on(new ComplaintCommented(LEAK, SOCIETY, STAFF, 1, AT));
        notices.on(new ComplaintCommented(LEAK, SOCIETY, RESIDENT, 2, AT));

        verify(notifications).tell(RESIDENT, new Notice(NoticeKind.COMPLAINT_COMMENT, 42, List.of("Leaking tap")));
        verify(notifications).tell(STAFF, new Notice(NoticeKind.COMPLAINT_COMMENT, 42, List.of("Leaking tap")));
    }

    @Test
    void theResidentCommentingOnAnUnassignedComplaintTellsNobody() {
        leak(null);

        notices.on(new ComplaintCommented(LEAK, SOCIETY, RESIDENT, 1, AT));

        verify(notifications, never()).tell(any(), any());
    }

    @Test
    void anUnknownComplaintOrAFailureTellsNobodyAndThrowsNothing() {
        given(complaints.participants(SOCIETY, LEAK)).willReturn(Optional.empty());
        assertThatCode(() -> notices.on(new ComplaintResolved(LEAK, SOCIETY, STAFF, AT))).doesNotThrowAnyException();
        verifyNoInteractions(notifications);

        given(complaints.participants(SOCIETY, LEAK)).willThrow(new IllegalStateException("database asleep"));
        assertThatCode(() -> notices.on(new ComplaintResolved(LEAK, SOCIETY, STAFF, AT))).doesNotThrowAnyException();
    }
}
