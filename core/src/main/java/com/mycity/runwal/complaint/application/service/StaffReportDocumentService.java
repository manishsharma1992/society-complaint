package com.mycity.runwal.complaint.application.service;

import com.mycity.runwal.complaint.application.port.AttendancePrinter;
import com.mycity.runwal.complaint.application.port.CurrentActor;
import com.mycity.runwal.complaint.application.port.ReportLabels;
import com.mycity.runwal.complaint.application.port.StaffAttendance;
import com.mycity.runwal.complaint.application.port.StaffDirectory;
import com.mycity.runwal.complaint.application.port.StaffHours;
import com.mycity.runwal.complaint.application.port.StaffReportPrinter;
import com.mycity.runwal.complaint.application.query.HoursWorkedView;
import com.mycity.runwal.complaint.application.query.PersonLabelView;
import com.mycity.runwal.complaint.application.query.StaffPerformanceQuery;
import com.mycity.runwal.complaint.application.query.StaffPerformanceView;
import com.mycity.runwal.complaint.application.query.TowerReportsView;
import com.mycity.runwal.complaint.application.query.PrintedAttendanceView;
import com.mycity.runwal.complaint.application.query.PrintedStaffReportView;
import com.mycity.runwal.complaint.application.query.ShiftWorkedView;
import com.mycity.runwal.complaint.domain.exception.InvalidComplaintException;
import com.mycity.runwal.complaint.domain.model.actor.Actor;
import com.mycity.runwal.complaint.domain.model.assignment.StaffMember;
import com.mycity.runwal.complaint.domain.model.report.ReportPeriod;
import com.mycity.runwal.complaint.domain.service.ComplaintAccessPolicy;
import com.mycity.runwal.shared.ddd.annotation.ApplicationService;
import com.mycity.runwal.shared.id.SocietyId;
import com.mycity.runwal.shared.id.TowerId;
import com.mycity.runwal.shared.id.UserId;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * The staff report as a PDF, for the society admin and tower admins (staff see their own numbers on screen only).
 * It has the same numbers as {@link StaffReportService}, with hours, names and a breakdown over time.
 */
@ApplicationService
public class StaffReportDocumentService {

    private static final String THE_APP = "Garden City Seva";
    /** Printed instead of a trade, which goes when someone stops being staff. */
    private static final String LEFT = "LEFT";
    private static final Set<String> LANGUAGES = Set.of("en", "hi", "mr");

    private final StaffReportService reports;
    private final ComplaintAccessPolicy accessPolicy;
    private final CurrentActor currentActor;
    private final StaffDirectory staffDirectory;
    private final StaffHours staffHours;
    private final ReportLabels labels;
    private final StaffReportPrinter printer;
    private final StaffAttendance attendance;
    private final AttendancePrinter attendancePrinter;
    private final Clock clock;

    public StaffReportDocumentService(StaffReportService reports, ComplaintAccessPolicy accessPolicy,
                                      CurrentActor currentActor, StaffDirectory staffDirectory, StaffHours staffHours,
                                      ReportLabels labels, StaffReportPrinter printer,
                                      StaffAttendance attendance, AttendancePrinter attendancePrinter, Clock clock) {
        this.reports = reports;
        this.accessPolicy = accessPolicy;
        this.currentActor = currentActor;
        this.staffDirectory = staffDirectory;
        this.staffHours = staffHours;
        this.labels = labels;
        this.printer = printer;
        this.attendance = attendance;
        this.attendancePrinter = attendancePrinter;
        this.clock = clock;
    }

    public byte[] create(StaffPerformanceQuery query, String language) {
        SocietyId societyId = new SocietyId(query.societyId());
        TowerId towerId = query.towerId() == null ? null : new TowerId(query.towerId());
        Actor actor = currentActor.actor();
        if (!accessPolicy.maySeeStaffReport(actor, societyId, towerId)) {
            throw new ActionNotAllowedException("Only the society admin or the tower's admin can print this report");
        }
        if (!LANGUAGES.contains(language)) {
            throw new InvalidComplaintException("The report is available in en, hi and mr");
        }
        return printer.print(describe(query, language, reports::report, actor.userId()));
    }

    /**
     * A tower's reports for a calendar month, for the monthly email: nobody is signed in, so no caller check. Empty
     * when nobody worked and there was nothing to do.
     */
    public Optional<TowerReportsView> monthFor(SocietyId societyId, TowerId towerId, YearMonth month) {
        Instant from = month.atDay(1).atStartOfDay(ReportPeriod.ZONE).toInstant();
        Instant to = month.plusMonths(1).atDay(1).atStartOfDay(ReportPeriod.ZONE).toInstant();
        PrintedStaffReportView report = describe(new StaffPerformanceQuery(societyId.value(), from, to, towerId.value()),
                "en", reports::reportForMailing, null);
        Map<Long, List<ShiftWorkedView>> shifts = attendance.shiftsBetween(societyId, from, to).stream()
                .collect(Collectors.groupingBy(shift -> shift.staffId().value()));
        List<PrintedAttendanceView.PersonView> people = report.rows().stream()
                .filter(row -> shifts.containsKey(row.performance().staffId()))
                .map(row -> person(row, shifts.get(row.performance().staffId()), from))
                .sorted(Comparator.comparing(PrintedAttendanceView.PersonView::name)).toList();
        if (people.isEmpty() && report.rows().stream().map(PrintedStaffReportView.RowView::performance)
                .allMatch(work -> work.assigned() == 0 && work.resolved() == 0 && work.openNow() == 0)) {
            return Optional.empty();
        }
        return Optional.of(new TowerReportsView(report.tower(), printer.print(report),
                attendancePrinter.print(new PrintedAttendanceView(report.society(), report.tower(), report.firstDay(),
                        report.lastDay(), report.madeOn(), report.madeBy(), people))));
    }

    private static PrintedAttendanceView.PersonView person(PrintedStaffReportView.RowView row,
                                                           List<ShiftWorkedView> shifts, Instant from) {
        long daysPresent = shifts.stream()
                .filter(shift -> !shift.review().equals("DISPUTED") && !shift.startedAt().isBefore(from))
                .map(shift -> shift.startedAt().atZone(ReportPeriod.ZONE).toLocalDate()).distinct().count();
        return new PrintedAttendanceView.PersonView(row.name(), row.trade(), shifts, (int) daysPresent,
                row.hours().minutes());
    }

    /** @param madeBy null when the app itself makes the report */
    private PrintedStaffReportView describe(StaffPerformanceQuery query, String language,
                                            Function<StaffPerformanceQuery, List<StaffPerformanceView>> performanceIn,
                                            UserId madeBy) {
        SocietyId societyId = new SocietyId(query.societyId());
        TowerId towerId = query.towerId() == null ? null : new TowerId(query.towerId());
        String tower = towerId == null ? null : labels.tower(societyId, towerId)
                .orElseThrow(() -> new InvalidComplaintException("There is no such tower"));
        ReportPeriod period = new ReportPeriod(query.from(), query.to());
        Map<Long, StaffPerformanceView> performance = byStaff(performanceIn.apply(query));
        Map<UserId, HoursWorkedView> hours = staffHours.workedBetween(societyId, period.from(), period.to());

        List<ReportPeriod> parts = period.parts();
        List<Map<Long, StaffPerformanceView>> performancePerPart = new ArrayList<>();
        List<Map<UserId, HoursWorkedView>> hoursPerPart = new ArrayList<>();
        for (ReportPeriod part : parts) {
            performancePerPart.add(byStaff(performanceIn.apply(new StaffPerformanceQuery(query.societyId(), part.from(),
                    part.to(), query.towerId()))));
            hoursPerPart.add(staffHours.workedBetween(societyId, part.from(), part.to()));
        }

        List<StaffMember> workingNow = staffDirectory.staffOf(societyId);
        Set<Long> staff = workingNow.stream()
                .filter(member -> !member.onCall() && (towerId == null || member.covers(towerId)))
                .map(member -> member.id().value()).collect(Collectors.toCollection(TreeSet::new));
        staff.addAll(performance.keySet());
        attendance.staffWhoWorked(societyId, towerId, period.from(), period.to()).forEach(id -> staff.add(id.value()));
        Set<UserId> stillHere = workingNow.stream().map(StaffMember::id).collect(Collectors.toSet());
        Set<UserId> people = staff.stream().map(UserId::new).collect(Collectors.toCollection(HashSet::new));
        if (madeBy != null) {
            people.add(madeBy);
        }
        Map<UserId, PersonLabelView> names = labels.people(societyId, people);

        List<PrintedStaffReportView.RowView> rows = staff.stream().map(id -> {
            UserId userId = new UserId(id);
            PersonLabelView person = names.getOrDefault(userId, new PersonLabelView("#" + id, null, false));
            List<PrintedStaffReportView.PartResultView> perPart = new ArrayList<>();
            for (int i = 0; i < parts.size(); i++) {
                perPart.add(new PrintedStaffReportView.PartResultView(
                        hoursPerPart.get(i).getOrDefault(userId, HoursWorkedView.NONE).minutes(),
                        performancePerPart.get(i).containsKey(id) ? performancePerPart.get(i).get(id).resolved() : 0));
            }
            return new PrintedStaffReportView.RowView(person.name(),
                    stillHere.contains(userId) || person.admin() ? person.trade() : LEFT,
                    hours.getOrDefault(userId, HoursWorkedView.NONE),
                    performance.getOrDefault(id, StaffPerformanceView.nothing(id)), perPart);
        }).sorted(Comparator.comparing((PrintedStaffReportView.RowView row) -> row.performance().resolved()).reversed()
                .thenComparing(PrintedStaffReportView.RowView::name)).toList();

        return new PrintedStaffReportView(labels.society(societyId).orElse(""), tower, period.firstDay(),
                period.lastDay(), LocalDate.now(clock.withZone(ReportPeriod.ZONE)),
                madeBy == null ? THE_APP : names.getOrDefault(madeBy, new PersonLabelView("#" + madeBy.value(), null, true)).name(),
                language, parts.stream().map(p -> new PrintedStaffReportView.PartView(p.firstDay(), p.lastDay())).toList(),
                rows);
    }

    private static Map<Long, StaffPerformanceView> byStaff(List<StaffPerformanceView> performance) {
        return performance.stream().collect(Collectors.toMap(StaffPerformanceView::staffId, Function.identity()));
    }
}
