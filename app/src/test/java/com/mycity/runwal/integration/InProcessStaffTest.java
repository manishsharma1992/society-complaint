package com.mycity.runwal.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;

import com.mycity.runwal.complaint.application.query.HoursWorkedView;
import com.mycity.runwal.complaint.application.query.PersonLabelView;
import com.mycity.runwal.complaint.application.query.ShiftWorkedView;
import com.mycity.runwal.identity.application.query.UserNameView;
import com.mycity.runwal.identity.application.query.UserNamesQuery;
import com.mycity.runwal.residency.application.query.ListTowersQuery;
import com.mycity.runwal.residency.application.query.TowerView;
import com.mycity.runwal.residency.application.service.ResidencyQueryService;
import com.mycity.runwal.workforce.application.query.AttendanceQuery;
import com.mycity.runwal.workforce.application.query.AttendanceView;
import com.mycity.runwal.workforce.application.query.ShiftHoursQuery;
import com.mycity.runwal.workforce.application.query.ShiftHoursView;
import java.time.Instant;
import java.util.Map;
import java.util.stream.LongStream;
import com.mycity.runwal.complaint.domain.model.assignment.StaffMember;
import com.mycity.runwal.identity.application.query.StaffMemberView;
import com.mycity.runwal.identity.application.query.StaffOfSocietyQuery;
import com.mycity.runwal.identity.application.service.UserDirectoryService;
import com.mycity.runwal.shared.id.SocietyId;
import com.mycity.runwal.shared.id.TowerId;
import com.mycity.runwal.shared.id.UserId;
import com.mycity.runwal.workforce.application.query.StaffOnDutyQuery;
import com.mycity.runwal.workforce.application.query.StaffWhoWorkedQuery;
import com.mycity.runwal.workforce.application.service.ShiftQueryService;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** Complaint Management learns who is on shift from Workforce and where staff work from Identity. */
class InProcessStaffTest {

    @Test
    void onShiftComesFromWorkforce() {
        ShiftQueryService shifts = mock(ShiftQueryService.class);
        given(shifts.staffOnDuty(new StaffOnDutyQuery(1))).willReturn(List.of(30L, 31L));

        assertThat(new InProcessStaffOnDuty(shifts).onDuty(new SocietyId(1))).containsExactlyInAnyOrder(new UserId(30), new UserId(31));
    }

    @Test
    void hoursOnShiftComeFromWorkforce() {
        ShiftQueryService shifts = mock(ShiftQueryService.class);
        Instant from = Instant.parse("2026-11-30T18:30:00Z");
        given(shifts.hoursOfEveryone(new ShiftHoursQuery(1, from, from.plusSeconds(86_400)))).willReturn(List.of(new ShiftHoursView(30, 2, 540, true)));

        assertThat(new InProcessStaffHours(shifts).workedBetween(new SocietyId(1), from, from.plusSeconds(86_400)))
                .containsOnly(Map.entry(new UserId(30), new HoursWorkedView(2, 540)));
    }

    @Test
    void attendanceComesFromWorkforce() {
        ShiftQueryService shifts = mock(ShiftQueryService.class);
        Instant from = Instant.parse("2026-11-30T18:30:00Z");
        Instant to = from.plusSeconds(86_400);
        given(shifts.attendance(new AttendanceQuery(1, from, to))).willReturn(List.of(new AttendanceView(30, from, null, 540, "NOT_REVIEWED")));

        assertThat(new InProcessStaffAttendance(shifts).shiftsBetween(new SocietyId(1), from, to))
                .containsExactly(new ShiftWorkedView(new UserId(30), from, null, 540, "NOT_REVIEWED"));
    }

    @Test
    void whoWorkedForATowerComesFromWorkforce() {
        ShiftQueryService shifts = mock(ShiftQueryService.class);
        Instant from = Instant.parse("2026-11-30T18:30:00Z");
        Instant to = from.plusSeconds(86_400);
        given(shifts.staffWhoWorked(new StaffWhoWorkedQuery(1, 7L, from, to))).willReturn(List.of(30L));
        given(shifts.staffWhoWorked(new StaffWhoWorkedQuery(1, null, from, to))).willReturn(List.of(30L, 31L));

        InProcessStaffAttendance attendance = new InProcessStaffAttendance(shifts);
        assertThat(attendance.staffWhoWorked(new SocietyId(1), new TowerId(7), from, to)).containsExactly(new UserId(30));
        assertThat(attendance.staffWhoWorked(new SocietyId(1), null, from, to)).hasSize(2);
    }

    @Test
    void namesOnTheReportComeFromIdentityInPortionsAndTowersFromResidency() {
        UserDirectoryService users = mock(UserDirectoryService.class);
        ResidencyQueryService residency = mock(ResidencyQueryService.class);
        List<Long> ids = LongStream.rangeClosed(1, 101).boxed().toList();
        given(users.namesOf(new UserNamesQuery(1, ids.subList(0, 100)))).willReturn(List.of(new UserNameView(1, "Asha", null, "PLUMBER", false, false)));
        given(users.namesOf(new UserNamesQuery(1, List.of(101L)))).willReturn(List.of(new UserNameView(101, "Ravi", null, null, true, false)));
        given(residency.towers(new ListTowersQuery(1))).willReturn(List.of(new TowerView(7, "B2", "Radiant", 30)));
        InProcessReportLabels labels = new InProcessReportLabels(users, residency);

        assertThat(labels.people(new SocietyId(1), ids.stream().map(UserId::new).toList())).containsOnly(
                Map.entry(new UserId(1), new PersonLabelView("Asha", "PLUMBER", false)), Map.entry(new UserId(101), new PersonLabelView("Ravi", null, true)));
        assertThat(labels.tower(new SocietyId(1), new TowerId(7))).contains("B2 Radiant");
        assertThat(labels.tower(new SocietyId(1), new TowerId(8))).isEmpty();
    }

    @Test
    void staffAndTheirTowersComeFromIdentity() {
        UserDirectoryService users = mock(UserDirectoryService.class);
        given(users.staffOf(new StaffOfSocietyQuery(1))).willReturn(List.of(
                new StaffMemberView(30, List.of(), false), new StaffMemberView(31, List.of(5L), true)));

        assertThat(new InProcessStaffDirectory(users).staffOf(new SocietyId(1))).containsExactly(
                new StaffMember(new UserId(30), Set.of(), false), new StaffMember(new UserId(31), Set.of(new TowerId(5)), true));
    }
}
