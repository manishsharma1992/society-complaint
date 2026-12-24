package com.mycity.runwal.complaint.application.service;

import static com.mycity.runwal.complaint.application.service.TestActors.SOCIETY;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.mycity.runwal.complaint.application.command.RateComplaintCommand;
import com.mycity.runwal.complaint.application.query.ComplaintRatingView;
import com.mycity.runwal.complaint.application.query.GetComplaintQuery;
import com.mycity.runwal.complaint.application.query.StaffPerformanceQuery;
import com.mycity.runwal.complaint.application.query.StaffPerformanceView;
import com.mycity.runwal.complaint.application.query.StaffRatingView;
import com.mycity.runwal.complaint.domain.model.actor.Actor;
import com.mycity.runwal.complaint.domain.model.category.ComplaintCategory;
import com.mycity.runwal.complaint.domain.model.category.ComplaintCategoryId;
import com.mycity.runwal.complaint.domain.model.complaint.Complaint;
import com.mycity.runwal.complaint.domain.model.complaint.ComplaintId;
import com.mycity.runwal.complaint.domain.model.complaint.ComplaintLocation;
import com.mycity.runwal.complaint.domain.model.complaint.ComplaintTitle;
import com.mycity.runwal.complaint.domain.service.ComplaintAccessPolicy;
import com.mycity.runwal.complaint.domain.service.SlaPolicy;
import com.mycity.runwal.shared.id.TowerId;
import com.mycity.runwal.shared.id.UserId;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;

/** Resident 10 raised complaints 1 to 5 in tower 7; staff member 30, who also manages tower 7, resolved them. */
class ComplaintRatingServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-20T06:00:00Z");

    private final InMemoryComplaints complaints = new InMemoryComplaints();
    private final TestActors.Switchable caller = new TestActors.Switchable(TestActors.resident(10));
    private final Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);
    private final ComplaintRatingService service =
            new ComplaintRatingService(complaints, new ComplaintAccessPolicy(), caller, clock);
    private final StaffReportService report =
            new StaffReportService(complaints, new ComplaintAccessPolicy(), caller, clock);

    ComplaintRatingServiceTest() {
        ComplaintCategory plumbing = new ComplaintCategory(new ComplaintCategoryId(1), SOCIETY, "Plumbing",
                Duration.ofHours(24), true);
        for (long id = 1; id <= 5; id++) {
            Complaint complaint = Complaint.raise(new ComplaintId(id), SOCIETY,
                    ComplaintLocation.commonArea(new TowerId(7)), plumbing, new ComplaintTitle("Leak"), null,
                    new UserId(10), NOW, new SlaPolicy());
            complaint.assignTo(new UserId(30), new UserId(1), NOW);
            complaint.startWork(new UserId(30), NOW);
            complaint.resolve(new UserId(30), NOW, null);
            complaints.save(complaint);
        }
    }

    private void rate(long complaintId, int stars) {
        service.rate(new RateComplaintCommand(1, complaintId, stars, null)).orElseThrow();
    }

    @Test
    void onlyWhoRaisedItMayRate() {
        assertThat(service.rate(new RateComplaintCommand(1, 1, 4, "Neat work")))
                .contains(new ComplaintRatingView(4, "Neat work", NOW, true));
        assertThat(service.rate(new RateComplaintCommand(1, 99, 4, null))).isEmpty();

        for (var other : new Actor[] {
                TestActors.resident(11), TestActors.staff(30), TestActors.societyAdmin(1)}) {
            caller.become(other);
            assertThatThrownBy(() -> rate(1, 5)).isInstanceOf(ActionNotAllowedException.class);
        }
    }

    @Test
    void aSingleRatingIsHiddenFromStaffAndOtherResidentsEvenIfTheStaffMemberManagesTheTower() {
        rate(1, 1);
        GetComplaintQuery query = new GetComplaintQuery(1, 1);

        caller.become(TestActors.societyAdmin(1));
        assertThat(service.ratingOf(query)).contains(new ComplaintRatingView(1, null, NOW, false));
        for (var other : new Actor[] {
                TestActors.resident(11), TestActors.staff(30), TestActors.staff(31), TestActors.towerAdmin(30, 7)}) {
            caller.become(other);
            assertThatThrownBy(() -> service.ratingOf(query)).isInstanceOf(ActionNotAllowedException.class);
        }
    }

    @Test
    void theAverageShowsFromTheFifthRating() {
        for (long id = 1; id <= 4; id++) {
            rate(id, 5);
        }
        assertThat(service.staffRatings(1)).isEmpty();
        StaffPerformanceQuery today = new StaffPerformanceQuery(1, NOW, NOW.plusSeconds(1), 7L);
        caller.become(TestActors.towerAdmin(30, 7));
        assertThat(report.report(today)).singleElement().returns(null, StaffPerformanceView::averageStars)
                .returns(0, StaffPerformanceView::ratings);
        caller.become(TestActors.towerAdmin(2, 7));
        assertThat(report.report(today)).singleElement().returns(5.0, StaffPerformanceView::averageStars)
                .returns(4, StaffPerformanceView::ratings);
        assertThat(report.reportForMailing(today)).as("the email says only that there are too few").singleElement()
                .returns(null, StaffPerformanceView::averageStars).returns(4, StaffPerformanceView::ratings);

        caller.become(TestActors.resident(10));
        rate(5, 2);
        assertThat(report.reportForMailing(today)).singleElement().returns(4.4, StaffPerformanceView::averageStars)
                .returns(5, StaffPerformanceView::ratings);
        caller.become(TestActors.staff(30));
        assertThat(service.staffRatings(1)).containsExactly(new StaffRatingView(30, 4.4, 5));
        assertThat(report.report(new StaffPerformanceQuery(1, NOW, NOW.plusSeconds(1), null))).singleElement()
                .returns(4.4, StaffPerformanceView::averageStars);
        assertThatThrownBy(() -> service.staffRatings(2)).isInstanceOf(ActionNotAllowedException.class);
    }
}
