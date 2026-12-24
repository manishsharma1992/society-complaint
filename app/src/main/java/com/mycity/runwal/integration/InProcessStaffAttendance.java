package com.mycity.runwal.integration;

import com.mycity.runwal.complaint.application.port.StaffAttendance;
import com.mycity.runwal.complaint.application.query.ShiftWorkedView;
import com.mycity.runwal.shared.id.SocietyId;
import com.mycity.runwal.shared.id.UserId;
import com.mycity.runwal.workforce.application.query.AttendanceQuery;
import com.mycity.runwal.workforce.application.service.ShiftQueryService;
import java.time.Instant;
import java.util.List;
import org.springframework.stereotype.Component;

/** Answers Complaint Management's "which shifts did staff work?" from Workforce, for the monthly email. */
@Component
class InProcessStaffAttendance implements StaffAttendance {

    private final ShiftQueryService shifts;

    InProcessStaffAttendance(ShiftQueryService shifts) {
        this.shifts = shifts;
    }

    @Override
    public List<ShiftWorkedView> shiftsBetween(SocietyId societyId, Instant from, Instant to) {
        return shifts.attendance(new AttendanceQuery(societyId.value(), from, to)).stream()
                .map(shift -> new ShiftWorkedView(new UserId(shift.staffId()), shift.startedAt(), shift.endedAt(),
                        shift.minutesCounted(), shift.review()))
                .toList();
    }
}
