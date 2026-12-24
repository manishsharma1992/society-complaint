package com.mycity.runwal.complaint.application.service;

import static org.assertj.core.api.Assertions.tuple;
import static com.mycity.runwal.complaint.application.service.TestActors.SOCIETY;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.mycity.runwal.complaint.application.port.StaffAttendance;
import com.mycity.runwal.complaint.application.port.ReportLabels;
import com.mycity.runwal.complaint.application.query.HoursWorkedView;
import com.mycity.runwal.complaint.application.query.PersonLabelView;
import com.mycity.runwal.complaint.application.query.StaffPerformanceQuery;
import com.mycity.runwal.complaint.application.query.PrintedAttendanceView;
import com.mycity.runwal.complaint.application.query.PrintedStaffReportView;
import com.mycity.runwal.complaint.application.query.ShiftWorkedView;
import com.mycity.runwal.complaint.application.query.TowerReportsView;
import com.mycity.runwal.complaint.domain.exception.InvalidComplaintException;
import com.mycity.runwal.complaint.domain.model.assignment.StaffMember;
import com.mycity.runwal.complaint.domain.model.category.ComplaintCategory;
import com.mycity.runwal.complaint.domain.model.category.ComplaintCategoryId;
import com.mycity.runwal.complaint.domain.model.complaint.Complaint;
import com.mycity.runwal.complaint.domain.model.complaint.ComplaintLocation;
import com.mycity.runwal.complaint.domain.model.complaint.ComplaintTitle;
import com.mycity.runwal.complaint.domain.service.ComplaintAccessPolicy;
import com.mycity.runwal.complaint.domain.service.SlaPolicy;
import com.mycity.runwal.shared.id.SocietyId;
import com.mycity.runwal.shared.id.TowerId;
import com.mycity.runwal.shared.id.UserId;
import java.util.HashSet;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** October to December 2026. Raju (30) works in tower 7, Sunil (31) in tower 3, Vijay (32) everywhere; 2 manages tower 7. */
class StaffReportDocumentServiceTest {

    private static final Instant OCT = Instant.parse("2026-09-30T18:30:00Z");
    private static final Instant JAN = Instant.parse("2026-12-31T18:30:00Z");
    private static final Instant NOV_5 = Instant.parse("2026-11-05T06:00:00Z");
    private static final ComplaintCategory PLUMBING = new ComplaintCategory(new ComplaintCategoryId(1), SOCIETY,
            "Plumbing", Duration.ofHours(24), true);

    private final InMemoryComplaints complaints = new InMemoryComplaints();
    private final TestActors.Switchable caller = new TestActors.Switchable(TestActors.societyAdmin(1));
    private PrintedStaffReportView printed;
    private PrintedAttendanceView attendance;
    /** Raju worked 8 hours on the 5th; his shift on the 6th is disputed. Sunil works in another tower. */
    private final List<ShiftWorkedView> shifts = List.of(
            new ShiftWorkedView(new UserId(30), NOV_5, NOV_5.plusSeconds(28_800), 480, "CONFIRMED"),
            new ShiftWorkedView(new UserId(31), NOV_5, NOV_5.plusSeconds(28_800), 480, "CONFIRMED"),
            new ShiftWorkedView(new UserId(30), NOV_5.plusSeconds(86_400), NOV_5.plusSeconds(90_000), 0, "DISPUTED"));
    /** Who worked for tower 7 in November; for the whole society Sunil too. */
    private final Set<UserId> workedForTower7 = new HashSet<>(Set.of(new UserId(30)));
    private final Clock clock = Clock.fixed(Instant.parse("2026-12-24T06:00:00Z"), ZoneOffset.UTC);
    private final StaffReportDocumentService service = new StaffReportDocumentService(
            new StaffReportService(complaints, new ComplaintAccessPolicy(), caller, clock), new ComplaintAccessPolicy(),
            caller, society -> List.of(new StaffMember(new UserId(30), Set.of(new TowerId(7)), false),
                    new StaffMember(new UserId(31), Set.of(new TowerId(3)), false),
                    new StaffMember(new UserId(32), Set.of(), false),
                    new StaffMember(new UserId(2), Set.of(new TowerId(7)), true)),
            (society, from, to) -> !NOV_5.isBefore(from) && NOV_5.isBefore(to)
                    ? Map.of(new UserId(30), new HoursWorkedView(1, 480)) : Map.of(),
            new Labels(), report -> {
                printed = report;
                return new byte[] {1};
            }, new Attendance(),
            sheet -> {
                attendance = sheet;
                return new byte[] {2};
            }, clock);

    StaffReportDocumentServiceTest() {
        Complaint leak = Complaint.raise(complaints.nextId(), SOCIETY, ComplaintLocation.commonArea(new TowerId(7)),
                PLUMBING, new ComplaintTitle("Leak"), null, new UserId(10), NOV_5, new SlaPolicy());
        leak.assignTo(new UserId(30), new UserId(1), NOV_5);
        leak.startWork(new UserId(30), NOV_5.plusSeconds(60));
        leak.resolve(new UserId(30), NOV_5.plusSeconds(3600), "Washer replaced");
        leak.pullDomainEvents();
        complaints.save(leak);
    }

    private static StaffPerformanceQuery quarter(Long towerId) {
        return new StaffPerformanceQuery(1, OCT, JAN, towerId);
    }

    @Test
    void listsEveryStaffMemberBestFirstWithHoursAndResultsPerMonth() {
        assertThat(service.create(quarter(null), "en")).containsExactly(1);

        assertThat(printed.tower()).isNull();
        assertThat(printed.madeBy()).isEqualTo("Person 1");
        assertThat(printed.madeOn()).isEqualTo(LocalDate.of(2026, 12, 24));
        assertThat(printed.lastDay()).isEqualTo(LocalDate.of(2026, 12, 31));
        assertThat(printed.parts()).hasSize(3);
        assertThat(printed.rows()).extracting(PrintedStaffReportView.RowView::name).containsExactly("Person 30", "#31", "Person 32");
        PrintedStaffReportView.RowView raju = printed.rows().getFirst();
        assertThat(raju.hours()).isEqualTo(new HoursWorkedView(1, 480));
        assertThat(raju.performance().resolved()).isEqualTo(1);
        assertThat(raju.perPart()).containsExactly(new PrintedStaffReportView.PartResultView(0, 0),
                new PrintedStaffReportView.PartResultView(480, 1), new PrintedStaffReportView.PartResultView(0, 0));
    }

    @Test
    void aTowerAdminGetsTheStaffOfTheirOwnTowerOnly() {
        caller.become(TestActors.towerAdmin(2, 7));
        service.create(quarter(7L), "mr");

        assertThat(printed.tower()).isEqualTo("Tower 7");
        assertThat(printed.rows()).extracting(PrintedStaffReportView.RowView::name).containsExactly("Person 30", "Person 32");
        assertThatThrownBy(() -> service.create(quarter(3L), "en")).isInstanceOf(ActionNotAllowedException.class);
        assertThatThrownBy(() -> service.create(quarter(null), "en")).isInstanceOf(ActionNotAllowedException.class);
    }

    @Test
    void staffAndResidentsGetNoPdf() {
        caller.become(TestActors.staff(30));
        assertThatThrownBy(() -> service.create(quarter(null), "en")).isInstanceOf(ActionNotAllowedException.class);
        caller.become(TestActors.resident(10));
        assertThatThrownBy(() -> service.create(quarter(7L), "en")).isInstanceOf(ActionNotAllowedException.class);
    }

    @Test
    void anUnknownLanguageOrTowerIsRefused() {
        assertThatThrownBy(() -> service.create(quarter(null), "../en")).isInstanceOf(InvalidComplaintException.class);
        assertThatThrownBy(() -> service.create(quarter(99L), "en")).isInstanceOf(InvalidComplaintException.class);
    }

    @Test
    void aMonthForATowerNeedsNoCallerAndHasTheTowersStaffOnly() {
        caller.become(null);

        TowerReportsView reports = service.monthFor(SOCIETY, new TowerId(7), YearMonth.of(2026, 11)).orElseThrow();

        assertThat(reports.tower()).isEqualTo("Tower 7");
        assertThat(reports.staffReport()).containsExactly(1);
        assertThat(reports.attendance()).containsExactly(2);
        assertThat(printed.rows()).extracting(PrintedStaffReportView.RowView::name).containsExactly("Person 30", "Person 32");
        assertThat(printed.madeBy()).isEqualTo("Garden City Seva");
        assertThat(printed.language()).isEqualTo("en");
        assertThat(attendance.firstDay()).isEqualTo(LocalDate.of(2026, 11, 1));
        assertThat(attendance.lastDay()).isEqualTo(LocalDate.of(2026, 11, 30));
        assertThat(attendance.people()).extracting(PrintedAttendanceView.PersonView::name).containsExactly("Person 30");
    }

    @Test
    void attendanceTotalsMatchTheStaffReport() {
        service.monthFor(SOCIETY, new TowerId(7), YearMonth.of(2026, 11));

        PrintedAttendanceView.PersonView raju = attendance.people().getFirst();
        assertThat(raju.shifts()).containsExactly(shifts.get(0), shifts.get(2));
        assertThat(raju.daysPresent()).as("not the disputed day").isEqualTo(1);
        assertThat(raju.minutes()).isEqualTo(480).isEqualTo(printed.rows().getFirst().hours().minutes());
    }

    @Test
    void aMonthWithoutShiftsOrComplaintsHasNoReports() {
        assertThat(service.monthFor(SOCIETY, new TowerId(3), YearMonth.of(2026, 12))).isEmpty();
        assertThat(printed).isNull();
    }

    @Test
    void whoeverLeftOrMovedAfterWorkingForTheTowerIsStillListed() {
        workedForTower7.addAll(Set.of(new UserId(31), new UserId(33)));

        service.monthFor(SOCIETY, new TowerId(7), YearMonth.of(2026, 11));

        assertThat(printed.rows()).extracting(PrintedStaffReportView.RowView::name, PrintedStaffReportView.RowView::trade)
                .containsExactly(tuple("Person 30", "PLUMBER"), tuple("#31", null), tuple("Person 32", null), tuple("Person 33", "LEFT"));
        assertThat(attendance.people()).extracting(PrintedAttendanceView.PersonView::name).containsExactly("#31", "Person 30");

        service.create(quarter(null), "en");
        assertThat(printed.rows()).extracting(PrintedStaffReportView.RowView::name).contains("Person 33");
        service.create(quarter(3L), "en");
        assertThat(printed.rows()).extracting(PrintedStaffReportView.RowView::name).containsExactly("#31", "Person 32");
    }

    @Test
    void onlySomeoneWhoNoLongerWorksHereHasLeft() {
        give(1); // the society admin takes a complaint
        give(34);

        service.monthFor(SOCIETY, new TowerId(7), YearMonth.of(2026, 11));

        assertThat(printed.rows()).extracting(PrintedStaffReportView.RowView::name, PrintedStaffReportView.RowView::trade)
                .contains(tuple("Person 1", null), tuple("Person 34", "LEFT"));
    }

    private void give(long staffId) {
        Complaint leak = Complaint.raise(complaints.nextId(), SOCIETY, ComplaintLocation.commonArea(new TowerId(7)),
                PLUMBING, new ComplaintTitle("Leak"), null, new UserId(10), NOV_5, new SlaPolicy());
        leak.assignTo(new UserId(staffId), new UserId(1), NOV_5);
        leak.pullDomainEvents();
        complaints.save(leak);
    }

    private final class Attendance implements StaffAttendance {
        @Override
        public List<ShiftWorkedView> shiftsBetween(SocietyId society, Instant from, Instant to) {
            return shifts.stream().filter(shift -> !shift.startedAt().isBefore(from) && shift.startedAt().isBefore(to)).toList();
        }

        @Override
        public Set<UserId> staffWhoWorked(SocietyId society, TowerId tower, Instant from, Instant to) {
            if (NOV_5.isBefore(from) || !NOV_5.isBefore(to)) {
                return Set.of();
            }
            return tower == null || tower.value() == 7 ? workedForTower7 : Set.of(new UserId(31));
        }
    }

    /** Identity has no name for Sunil (31). */
    private static final class Labels implements ReportLabels {
        @Override
        public Map<UserId, PersonLabelView> people(SocietyId societyId, Collection<UserId> userIds) {
            return userIds.stream().filter(id -> id.value() != 31).collect(java.util.stream.Collectors.toMap(id -> id,
                    id -> new PersonLabelView("Person " + id.value(), id.value() == 30 ? "PLUMBER" : null, id.value() == 1)));
        }

        @Override
        public Optional<String> society(SocietyId societyId) {
            return Optional.of("Runwal MyCity");
        }

        @Override
        public Optional<String> tower(SocietyId societyId, TowerId towerId) {
            return towerId.value() == 99 ? Optional.empty() : Optional.of("Tower " + towerId.value());
        }
    }
}
