package com.mycity.runwal.integration;

import com.mycity.runwal.complaint.application.port.StaffHours;
import com.mycity.runwal.complaint.application.query.HoursWorkedView;
import com.mycity.runwal.shared.id.SocietyId;
import com.mycity.runwal.shared.id.UserId;
import com.mycity.runwal.workforce.application.query.ShiftHoursQuery;
import com.mycity.runwal.workforce.application.service.ShiftQueryService;
import java.time.Instant;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

/** Answers Complaint Management's "how long were staff on shift?" from Workforce. The report checks its caller. */
@Component
class InProcessStaffHours implements StaffHours {

    private final ShiftQueryService shifts;

    InProcessStaffHours(ShiftQueryService shifts) {
        this.shifts = shifts;
    }

    @Override
    public Map<UserId, HoursWorkedView> workedBetween(SocietyId societyId, Instant from, Instant to) {
        return shifts.hoursOfEveryone(new ShiftHoursQuery(societyId.value(), from, to)).stream().collect(Collectors.toMap(
                staff -> new UserId(staff.staffId()),
                staff -> new HoursWorkedView(staff.shifts(), staff.minutesWorked())));
    }
}
