package com.mycity.runwal.complaint.application.port;

import com.mycity.runwal.complaint.application.query.ShiftWorkedView;
import com.mycity.runwal.shared.id.SocietyId;
import java.time.Instant;
import java.util.List;

/** Every shift staff worked, kept in the Workforce context; only for the society's admins. */
public interface StaffAttendance {

    /** Shifts in [from, to) across the whole society, oldest first. */
    List<ShiftWorkedView> shiftsBetween(SocietyId societyId, Instant from, Instant to);
}
